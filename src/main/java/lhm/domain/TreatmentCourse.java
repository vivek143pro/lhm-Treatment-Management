package lhm.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lhm.util.Ocl;
import lhm.util.Require;

/**
 * The central class. Owns the items, estimates and partner requests (composition) and enforces
 * the lifecycle rules, so the system class never needs to know them (information expert).
 *
 * Lifecycle: DRAFT -> AGREED -> ACTIVE -> COMPLETED, with CANCELLED reachable from DRAFT, AGREED or ACTIVE
 * and restart() moving CANCELLED/COMPLETED back to DRAFT.
 */
public class TreatmentCourse {
    /** BR2: fee added to the estimate when a course is restarted. */
    public static final double RESTART_FEE = 100.00;
    public static final int DEFAULT_DURATION_DAYS = 30;

    private final String courseId;
    private final Client client;
    private final ContactPractitioner contactPractitioner;
    private CourseStatus status = CourseStatus.DRAFT;
    private final LocalDate startDate;
    private LocalDate plannedEndDate;
    private LocalDate completionDate;
    private double finalCost;
    private int restartCount;
    private InsurancePolicy insurancePolicy;

    private final List<TreatmentItem> items = new ArrayList<>();
    private final List<Specialist> specialists = new ArrayList<>();
    private final List<CostEstimate> estimates = new ArrayList<>();
    private final List<ExternalServiceRequest> externalRequests = new ArrayList<>();

    /**
     * OCL-08 (multiplicity 1): a course always has exactly one contact practitioner and one client.
     * context TreatmentCourse inv: self.contactPractitioner->size() = 1 and self.client->size() = 1
     */
    public TreatmentCourse(String courseId, Client client, ContactPractitioner contactPractitioner) {
        this.courseId = Require.text(courseId, "courseId");
        this.client = Require.notNull(client, "client");
        this.contactPractitioner = Require.notNull(contactPractitioner, "contactPractitioner");
        this.startDate = LocalDate.now();
        this.plannedEndDate = startDate.plusDays(DEFAULT_DURATION_DAYS);
        client.addCourse(this);
    }

    // ---- building the course ----

    /**
     * OCL-12 (lifecycle):
     * context TreatmentCourse::addItem(item : TreatmentItem)
     * pre: self.status = CourseStatus::DRAFT
     */
    public void addItem(TreatmentItem item) {
        requireStatus("OCL-12", CourseStatus.DRAFT);
        items.add(Require.notNull(item, "item"));
    }

    /**
     * OCL-08 (multiplicity 0..*, no duplicates):
     * context TreatmentCourse::addSpecialist(s : Specialist)
     * pre: not self.specialists->includes(s)
     */
    public void addSpecialist(Specialist specialist) {
        requireStatus("OCL-12", CourseStatus.DRAFT, CourseStatus.AGREED, CourseStatus.ACTIVE);
        Require.notNull(specialist, "specialist");
        Ocl.pre("OCL-08", !specialists.contains(specialist),
                specialist.getName() + " is already allocated to " + courseId);
        specialists.add(specialist);
    }

    /**
     * OCL-04 (BR4):
     * context TreatmentCourse::addExternalRequest(r : ExternalServiceRequest)
     * pre: r.isAccepted()
     */
    public void addExternalRequest(ExternalServiceRequest request) {
        requireStatus("OCL-12", CourseStatus.DRAFT, CourseStatus.ACTIVE);
        Ocl.pre("OCL-04", Require.notNull(request, "request").isAccepted(),
                "only an accepted partner request can be added to a course");
        externalRequests.add(request);
    }

    /**
     * OCL-09 (navigation, multiplicity 0..1):
     * context TreatmentCourse::setInsurancePolicy(p : InsurancePolicy)
     * pre: self.client.policies->includes(p)
     */
    public void setInsurancePolicy(InsurancePolicy policy) {
        requireStatus("OCL-12", CourseStatus.DRAFT, CourseStatus.ACTIVE);
        Require.notNull(policy, "policy");
        Ocl.pre("OCL-09", client.getPolicies().contains(policy),
                "policy " + policy.getPolicyNumber() + " does not belong to " + client.getFullName());
        this.insurancePolicy = policy;
    }

    // ---- cost ----

    /**
     * Creates a new CostEstimate from the items (polymorphic calculateCost()), accepted partner charges (BR4),
     * the restart fee (BR2) and, if a policy is attached, the surcharge (BR3) and the insurer's cover.
     * Earlier estimates are kept as history.
     *
     * OCL-07 (multiplicity 1..*):  pre:  self.items->size() >= 1
     * OCL-03 (BR3):  post: if self.insurancePolicy->notEmpty()
     *                      then result.insuranceSurcharge = self.insurancePolicy.surchargeRate * result.baseCost
     *                      else result.insuranceSurcharge = 0 endif
     * OCL-04 (BR4):  post: result.partnerCharges =
     *                      self.externalRequests->select(r | r.isAccepted())->collect(r | r.providerCharge)->sum()
     * OCL-07:        post: self.estimates->size() = self.estimates@pre->size() + 1
     */
    public CostEstimate calculateEstimate() {
        requireStatus("OCL-12", CourseStatus.DRAFT, CourseStatus.ACTIVE);
        Ocl.pre("OCL-07", !items.isEmpty(), "a course needs at least one treatment item before it can be estimated");
        int sizeBefore = estimates.size();

        double fee = restartCount > 0 ? RESTART_FEE : 0.0;
        CostEstimate estimate = new CostEstimate(courseId + "-E" + (estimates.size() + 1),
                itemsTotal(), partnerTotal(), fee);
        if (insurancePolicy != null) {
            estimate.addSurcharge(insurancePolicy.getSurcharge(estimate));
            estimate.applyCover(insurancePolicy.calculateCover(estimate));
        }
        estimates.add(estimate);

        double expectedSurcharge = insurancePolicy == null ? 0.0
                : insurancePolicy.getSurchargeRate() * estimate.getBaseCost();
        Ocl.post("OCL-03", Ocl.same(estimate.getInsuranceSurcharge(), expectedSurcharge),
                "BR3 - the surcharge must equal surchargeRate x base cost");
        Ocl.post("OCL-04", Ocl.same(estimate.getPartnerCharges(), partnerTotal()),
                "BR4 - partner charges must equal the sum of the accepted requests");
        Ocl.post("OCL-07", estimates.size() == sizeBefore + 1, "the estimate history must grow by exactly one");
        return estimate;
    }

    /** True if the latest estimate still matches the items and partner charges on the course. */
    public boolean isEstimateCurrent() {
        CostEstimate latest = getLatestEstimate();
        return latest != null
                && Ocl.same(latest.getBaseCost(), itemsTotal())
                && Ocl.same(latest.getPartnerCharges(), partnerTotal());
    }

    // ---- lifecycle ----

    /**
     * OCL-01 (BR1):
     * context TreatmentCourse::markAgreed()
     * pre: self.status = CourseStatus::DRAFT
     * pre: self.estimates->notEmpty() and self.estimates->last().agreed = true
     */
    public void markAgreed() {
        requireStatus("OCL-01", CourseStatus.DRAFT);
        CostEstimate latest = getLatestEstimate();
        Ocl.pre("OCL-01", latest != null && latest.isAgreed(),
                "BR1 - the client must agree the estimate before treatment starts");
        Ocl.pre("OCL-01", isEstimateCurrent(),
                "the agreed estimate is out of date - estimate again before activating");
        status = CourseStatus.AGREED;
    }

    /**
     * OCL-01 (BR1):
     * context TreatmentCourse::activate()
     * pre: self.status = CourseStatus::AGREED
     */
    public void activate() {
        requireStatus("OCL-01", CourseStatus.AGREED);
        status = CourseStatus.ACTIVE;
    }

    /**
     * OCL-12 (lifecycle and dates):
     * context TreatmentCourse::editPlan(newEndDate : Date)
     * pre: self.status = CourseStatus::ACTIVE and newEndDate >= self.startDate
     * post: self.plannedEndDate = newEndDate
     */
    public void editPlan(LocalDate newEndDate) {
        requireStatus("OCL-12", CourseStatus.ACTIVE);
        Require.notNull(newEndDate, "newEndDate");
        Ocl.pre("OCL-12", !newEndDate.isBefore(startDate), "the end date cannot be before the start date");
        this.plannedEndDate = newEndDate;
    }

    /**
     * OCL-12 (lifecycle):
     * context TreatmentCourse::cancel()
     * pre: Set{DRAFT, AGREED, ACTIVE}->includes(self.status)
     * post: self.status = CourseStatus::CANCELLED
     */
    public void cancel() {
        requireStatus("OCL-12", CourseStatus.DRAFT, CourseStatus.AGREED, CourseStatus.ACTIVE);
        status = CourseStatus.CANCELLED;
    }

    /**
     * OCL-02 (BR2):
     * context TreatmentCourse::restart() : CostEstimate
     * pre:  Set{CANCELLED, COMPLETED}->includes(self.status)
     * post: self.status = CourseStatus::DRAFT
     * post: self.restartCount = self.restartCount@pre + 1
     * post: result.restartFee = 100.0
     */
    public CostEstimate restart() {
        requireStatus("OCL-02", CourseStatus.CANCELLED, CourseStatus.COMPLETED);
        Ocl.pre("OCL-07", !items.isEmpty(), "a course with no items cannot be restarted");
        int countBefore = restartCount;
        restartCount++;
        status = CourseStatus.DRAFT;
        completionDate = null;
        finalCost = 0.0;
        CostEstimate estimate = calculateEstimate();
        Ocl.post("OCL-02", status == CourseStatus.DRAFT && restartCount == countBefore + 1
                        && Ocl.same(estimate.getRestartFee(), RESTART_FEE),
                "BR2 - a restart must return to DRAFT with the restart fee added");
        return estimate;
    }

    /**
     * OCL-13:
     * context TreatmentCourse::complete(finalCost : Real)
     * pre:  self.status = CourseStatus::ACTIVE and finalCost >= 0
     * post: self.status = CourseStatus::COMPLETED and self.finalCost = finalCost and self.completionDate->notEmpty()
     */
    public void complete(double finalCost) {
        requireStatus("OCL-13", CourseStatus.ACTIVE);
        this.finalCost = Require.nonNegative(finalCost, "finalCost");
        this.completionDate = LocalDate.now();
        status = CourseStatus.COMPLETED;
        Ocl.post("OCL-13", status == CourseStatus.COMPLETED && completionDate != null
                        && Ocl.same(this.finalCost, finalCost),
                "a completed course must have its status, completion date and final cost recorded");
    }

    // ---- helpers ----

    private double itemsTotal() {
        double total = 0.0;
        for (TreatmentItem item : items) {
            total += item.calculateCost();
        }
        return total;
    }

    private double partnerTotal() {
        double total = 0.0;
        for (ExternalServiceRequest request : externalRequests) {
            if (request.isAccepted()) {
                total += request.getProviderCharge();
            }
        }
        return total;
    }

    private void requireStatus(String oclId, CourseStatus... allowed) {
        boolean ok = false;
        for (CourseStatus s : allowed) {
            ok = ok || status == s;
        }
        Ocl.pre(oclId, ok, "course " + courseId + " is " + status + " - operation not allowed");
    }

    // ---- getters ----

    public CourseStatus getStatus() { return status; }
    public String getCourseId() { return courseId; }
    public Client getClient() { return client; }
    public ContactPractitioner getContactPractitioner() { return contactPractitioner; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getPlannedEndDate() { return plannedEndDate; }
    public LocalDate getCompletionDate() { return completionDate; }
    public double getFinalCost() { return finalCost; }
    public int getRestartCount() { return restartCount; }
    public InsurancePolicy getInsurancePolicy() { return insurancePolicy; }
    public List<TreatmentItem> getItems() { return Collections.unmodifiableList(items); }
    public List<Specialist> getSpecialists() { return Collections.unmodifiableList(specialists); }
    public List<CostEstimate> getEstimateHistory() { return Collections.unmodifiableList(estimates); }
    public List<ExternalServiceRequest> getExternalRequests() { return Collections.unmodifiableList(externalRequests); }

    public CostEstimate getLatestEstimate() {
        return estimates.isEmpty() ? null : estimates.get(estimates.size() - 1);
    }
}
