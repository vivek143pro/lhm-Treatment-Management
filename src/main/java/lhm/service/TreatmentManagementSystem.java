package lhm.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lhm.domain.Client;
import lhm.domain.ContactPractitioner;
import lhm.domain.CostEstimate;
import lhm.domain.CourseStatus;
import lhm.domain.ExternalServiceRequest;
import lhm.domain.InsurancePolicy;
import lhm.domain.MedicalRecord;
import lhm.domain.PartnerHospital;
import lhm.domain.Practitioner;
import lhm.domain.Specialist;
import lhm.domain.TreatmentCourse;
import lhm.domain.TreatmentItem;
import lhm.exception.AllergyConflictException;
import lhm.exception.BusinessRuleException;
import lhm.exception.EntityNotFoundException;
import lhm.exception.RecordsUnavailableException;
import lhm.util.Ocl;
import lhm.gateway.RecordsGateway;
import lhm.notification.CourseActivatedNotification;
import lhm.notification.CourseCancelledNotification;
import lhm.notification.Notifiable;
import lhm.notification.Notification;
import lhm.notification.PlanChangedNotification;
import lhm.util.Require;

/**
 * Facade: the single entry point for the Manage Treatment Course use case (13 public methods).
 * It holds no business rules - it finds the right object and delegates to it.
 */
public class TreatmentManagementSystem implements ITreatmentCourseService {
    private final List<TreatmentCourse> courses = new ArrayList<>();
    private final List<Client> clients;
    private final List<Practitioner> practitioners;
    private final List<PartnerHospital> hospitals;
    private final RecordsGateway records;
    private int courseSequence = 1;
    private int requestSequence = 1;

    public TreatmentManagementSystem(RecordsGateway records, List<Client> clients,
                                     List<Practitioner> practitioners, List<PartnerHospital> hospitals) {
        this.records = Require.notNull(records, "records");
        this.clients = new ArrayList<>(Require.notNull(clients, "clients"));
        this.practitioners = new ArrayList<>(Require.notNull(practitioners, "practitioners"));
        this.hospitals = new ArrayList<>(Require.notNull(hospitals, "hospitals"));
    }

    /**
     * Step 1: create a draft course for the client.
     * OCL-08: context TreatmentManagementSystem::openCourse(clientId : String, contactId : String)
     *         pre: self.practitioners->any(p | p.practitionerId = contactId).oclIsKindOf(ContactPractitioner)
     */
    @Override
    public TreatmentCourse openCourse(String clientId, String contactId) {
        Client client = findClient(clientId);
        Practitioner practitioner = findPractitioner(contactId);
        Ocl.pre("OCL-08", practitioner instanceof ContactPractitioner, "only a Contact Practitioner can open a course");
        TreatmentCourse course = new TreatmentCourse(String.format("C-%03d", courseSequence++),
                client, (ContactPractitioner) practitioner);
        courses.add(course);
        return course;
    }

    /** Step 2: fetch history and allergies. If the Records System is down the history is marked unverified (E3). */
    @Override
    public MedicalRecord reviewHistory(String clientId) {
        Client client = findClient(clientId);
        MedicalRecord record;
        try {
            record = records.fetchMedicalRecord(clientId);
        } catch (RecordsUnavailableException e) {
            record = MedicalRecord.unverified(clientId);
        }
        client.setMedicalRecord(record);
        return record;
    }

    /**
     * Step 3: allergy check, then add the item.
     * OCL-06 (multiplicity: a client has one MedicalRecord):
     *   context TreatmentManagementSystem::addItem(courseId : String, item : TreatmentItem)
     *   pre: let course : TreatmentCourse = self.courses->any(c | c.courseId = courseId) in
     *        course.client.medicalRecord->notEmpty()
     * OCL-05 (navigation, flow E1):
     *   pre: let course : TreatmentCourse = self.courses->any(c | c.courseId = courseId) in
     *        not (course.client.medicalRecord.allergies
     *               ->exists(a | item.name.toLower().indexOf(a.toLower()) > 0))
     */
    @Override
    public void addItem(String courseId, TreatmentItem item) {
        TreatmentCourse course = findCourse(courseId);
        MedicalRecord record = course.getClient().getMedicalRecord();
        Ocl.pre("OCL-06", record != null, "review the client's history before adding items");
        if (record.hasAllergyTo(item)) {
            throw new AllergyConflictException("OCL-05 pre-condition failed: allergy warning - "
                    + course.getClient().getFullName() + " is allergic to something in '" + item.getName()
                    + "', revise the item");
        }
        course.addItem(item);
    }

    /** Step 4. OCL-08: pre: the practitioner is a Specialist and is not already allocated (checked in the course). */
    @Override
    public void allocateSpecialist(String courseId, String specialistId) {
        findCourse(courseId).addSpecialist(findSpecialist(specialistId));
    }

    /** Step 5. */
    @Override
    public CostEstimate estimateCost(String courseId) {
        return findCourse(courseId).calculateEstimate();
    }

    /** Step 6 (BR1): mark the estimate agreed and, for a draft course, move it to AGREED, activate it and notify. */
    @Override
    public void agreeEstimate(String courseId) {
        TreatmentCourse course = findCourse(courseId);
        CostEstimate estimate = course.getLatestEstimate();
        Ocl.pre("OCL-01", estimate != null, "estimate the cost before it can be agreed");
        Ocl.pre("OCL-01", course.isEstimateCurrent(), "the estimate is out of date - estimate again before agreeing");
        estimate.agree();
        if (course.getStatus() == CourseStatus.DRAFT) {
            course.markAgreed();
            course.activate();
            notifyParties(courseId, "Course activated");
        }
    }

    /** A4: if the insurer confirms cover, attach the policy and re-estimate with surcharge and cover; else the client pays in full (E4). */
    @Override
    public CostEstimate applyInsurance(String courseId, String policyId) {
        TreatmentCourse course = findCourse(courseId);
        InsurancePolicy policy = course.getClient().findPolicy(policyId)
                .orElseThrow(() -> new BusinessRuleException("OCL-09 pre-condition failed: policy " + policyId
                        + " does not belong to " + course.getClient().getFullName()));
        CostEstimate current = course.getLatestEstimate();
        if (current == null) {
            throw new BusinessRuleException("Estimate the cost before applying insurance");
        }
        if (!policy.getInsurer().confirmCover(policy, current)) {
            return current;
        }
        course.setInsurancePolicy(policy);
        return course.calculateEstimate();
    }

    /** A5 (BR4): ask a partner hospital for a service; if accepted its charge counts in the next estimate. */
    @Override
    public ExternalServiceRequest requestPartnerService(String courseId, String hospitalId, String service) {
        TreatmentCourse course = findCourse(courseId);
        PartnerHospital hospital = findHospital(hospitalId);
        double charge = hospital.offers(service) ? hospital.getChargeFor(service) : 0.0;
        ExternalServiceRequest request = new ExternalServiceRequest(
                String.format("R-%03d", requestSequence++), hospital, service, charge);
        if (hospital.acceptRequest(request)) {
            course.addExternalRequest(request);
        }
        return request;
    }

    /** A1: change the planned end date, re-estimate and notify. */
    @Override
    public CostEstimate editPlan(String courseId, LocalDate newEndDate) {
        findCourse(courseId).editPlan(newEndDate);
        CostEstimate estimate = estimateCost(courseId);
        notifyParties(courseId, "Plan changed");
        return estimate;
    }

    /** A2 / E2: cancel and notify. */
    @Override
    public void cancelCourse(String courseId) {
        findCourse(courseId).cancel();
        notifyParties(courseId, "Cancelled at the request of the client or practitioner");
    }

    /** A3 (BR2): restart with the extra fee and notify. The new estimate must be agreed again (BR1). */
    @Override
    public CostEstimate restartCourse(String courseId) {
        CostEstimate estimate = findCourse(courseId).restart();
        notifyParties(courseId, "Course restarted");
        return estimate;
    }

    /** Step 9: complete the course and save the final record. */
    @Override
    public void completeCourse(String courseId, double finalCost) {
        TreatmentCourse course = findCourse(courseId);
        course.complete(finalCost);
        records.saveFinalRecord(course);
    }

    /**
     * Bridge client. For each recipient: create the refined notification that matches the course state,
     * give it the recipient's preferred channel and send. The message is used as the cancellation reason.
     */
    @Override
    public void notifyParties(String courseId, String message) {
        TreatmentCourse course = findCourse(courseId);
        for (Notifiable recipient : recipientsOf(course)) {
            Notification notification = createNotification(recipient, course, message);
            notification.setChannel(recipient.getPreferredChannel());
            notification.send();
        }
    }

    // ---- private helpers ----

    private Notification createNotification(Notifiable recipient, TreatmentCourse course, String message) {
        CostEstimate latest = course.getLatestEstimate();
        switch (course.getStatus()) {
            case CANCELLED:
                return new CourseCancelledNotification(recipient, course.getCourseId(), message);
            case ACTIVE:
                if (latest != null && latest.isAgreed()) {
                    return new CourseActivatedNotification(recipient, course.getCourseId(), course.getStartDate());
                }
                return new PlanChangedNotification(recipient, course.getCourseId(),
                        course.getPlannedEndDate(), latest == null ? 0.0 : latest.getTotal());
            case DRAFT:
                if (course.getRestartCount() > 0 && latest != null) {
                    return new PlanChangedNotification(recipient, course.getCourseId(),
                            course.getPlannedEndDate(), latest.getTotal());
                }
                throw new BusinessRuleException("No notification is defined for a new draft course");
            default:
                throw new BusinessRuleException("No notification is defined for a " + course.getStatus() + " course");
        }
    }

    private List<Notifiable> recipientsOf(TreatmentCourse course) {
        List<Notifiable> recipients = new ArrayList<>();
        recipients.add(course.getClient());
        recipients.add(course.getContactPractitioner());
        recipients.addAll(course.getSpecialists());
        return recipients;
    }

    private TreatmentCourse findCourse(String courseId) {
        return courses.stream().filter(c -> c.getCourseId().equals(courseId)).findFirst()
                .orElseThrow(() -> new EntityNotFoundException("No course " + courseId));
    }

    private Client findClient(String clientId) {
        return clients.stream().filter(c -> c.getClientId().equals(clientId)).findFirst()
                .orElseThrow(() -> new EntityNotFoundException("No client " + clientId));
    }

    private Practitioner findPractitioner(String practitionerId) {
        return practitioners.stream().filter(p -> p.getPractitionerId().equals(practitionerId)).findFirst()
                .orElseThrow(() -> new EntityNotFoundException("No practitioner " + practitionerId));
    }

    private Specialist findSpecialist(String specialistId) {
        Practitioner practitioner = findPractitioner(specialistId);
        Ocl.pre("OCL-08", practitioner instanceof Specialist, practitioner.getName() + " is not a Specialist");
        return (Specialist) practitioner;
    }

    private PartnerHospital findHospital(String hospitalId) {
        return hospitals.stream().filter(h -> h.getHospitalId().equals(hospitalId)).findFirst()
                .orElseThrow(() -> new EntityNotFoundException("No partner hospital " + hospitalId));
    }
}
