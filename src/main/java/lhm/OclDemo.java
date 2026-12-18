package lhm;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lhm.domain.*;
import lhm.gateway.InMemoryRecordsGateway;
import lhm.notification.EmailChannel;
import lhm.notification.PushChannel;
import lhm.notification.SmsChannel;
import lhm.service.ITreatmentCourseService;
import lhm.service.TreatmentManagementSystem;

/**
 * Task 2 demo: runs every OCL constraint (OCL-01 to OCL-13) once with a violation (the constraint must be
 * caught) and once with valid data (the constraint is satisfied). Each rule gets a fresh set of seed data.
 */
public class OclDemo {
    private static int detected = 0;
    private static int missed = 0;

    /** Fresh seed data for one rule. */
    private static final class Fixture {
        final InMemoryRecordsGateway records = new InMemoryRecordsGateway();
        final ITreatmentCourseService system;
        final Insurer insurer = new Insurer("INS1", "SafeLife");

        Fixture() {
            EmailChannel email = new EmailChannel("smtp.lhm.example");
            SmsChannel sms = new SmsChannel("LHM");
            PushChannel push = new PushChannel("lhm-app");
            Client vivek = new Client("CL1", "Vivek Gubbala", "vivek.gubbala@example.com", "+971501234567", email);
            Client aisha = new Client("CL2", "Aisha Adil", "aisha.adil@example.com", "+971521234567", sms);
            vivek.addPolicy(new InsurancePolicy("POL-1", insurer, 0.10, 80));
            aisha.addPolicy(new InsurancePolicy("POL-2", insurer, 0.05, 50));
            ContactPractitioner contact = new ContactPractitioner("P1", "Suresh Rao", "suresh.rao@lhm.example", email, "Cardiology");
            Specialist surgeon = new Specialist("P2", "Nagaraju Gubbala", "nagaraju.gubbala@lhm.example", push, "Surgeon");
            PartnerHospital partner = new PartnerHospital("H1", "City Imaging Centre", Map.of("MRI scan", 450.0));
            records.addRecord("CL1", new MedicalRecord("MR-1", List.of("Penicillin"), "Hypertension, 2023 check-up"));
            records.addRecord("CL2", new MedicalRecord("MR-2", List.of(), "No significant history"));
            system = new TreatmentManagementSystem(records, List.of(vivek, aisha), List.of(contact, surgeon), List.of(partner));
        }

        /** Vivek's course with history reviewed and two items added. */
        TreatmentCourse readyCourse() {
            TreatmentCourse course = system.openCourse("CL1", "P1");
            system.reviewHistory("CL1");
            system.addItem(course.getCourseId(), new Consultation("C1", "Cardiology consultation", 1.5, 120.0));
            system.addItem(course.getCourseId(), new Operation("O1", "Angioplasty", 900.0, 1500.0));
            return course;
        }
    }

    public static void main(String[] args) {
        ocl01(); ocl02(); ocl03(); ocl04(); ocl05(); ocl06(); ocl07();
        ocl08(); ocl09(); ocl10(); ocl11(); ocl12(); ocl13();
        System.out.println("\nSummary: " + detected + " violations detected, " + missed + " missed");
    }

    private static void ocl01() {
        header("OCL-01", "BR1 - the estimate must be agreed before treatment starts (pre-condition)");
        Fixture f = new Fixture();
        TreatmentCourse c = f.readyCourse();
        String id = c.getCourseId();
        f.system.estimateCost(id);
        violation("markAgreed() while the estimate is not agreed", c::markAgreed);
        violation("activate() on a DRAFT course", c::activate);
        f.system.agreeEstimate(id);
        satisfied("after agreeEstimate()", "status = " + c.getStatus());
    }

    private static void ocl02() {
        header("OCL-02", "BR2 - restarting adds a fee (pre- and post-condition)");
        Fixture f = new Fixture();
        TreatmentCourse c = f.readyCourse();
        String id = c.getCourseId();
        f.system.estimateCost(id);
        f.system.agreeEstimate(id);
        violation("restartCourse() on an ACTIVE course", () -> f.system.restartCourse(id));
        f.system.completeCourse(id, 2500.0);
        CostEstimate e = f.system.restartCourse(id);
        satisfied("restart after completion", "status = " + c.getStatus() + ", restartCount = "
                + c.getRestartCount() + ", restartFee = " + money(e.getRestartFee()));
    }

    private static void ocl03() {
        header("OCL-03", "BR3 - insurer surcharge = surchargeRate x base cost (post-condition)");
        Fixture f = new Fixture();
        TreatmentCourse c = f.readyCourse();
        f.system.estimateCost(c.getCourseId());
        CostEstimate e = f.system.applyInsurance(c.getCourseId(), "POL-1");
        satisfied("surcharge", "0.10 x " + money(e.getBaseCost()) + " = " + money(e.getInsuranceSurcharge()));
        satisfied("cover", "insurer covers " + money(e.getCoveredAmount()) + " of " + money(e.getTotal())
                + ", client pays " + money(e.getClientPayable()));
        System.out.println("  Note      : a post-condition is checked inside calculateEstimate() and cannot be broken through the public API.");
    }

    private static void ocl04() {
        header("OCL-04", "BR4 - partner charges = sum of accepted requests (pre- and post-condition)");
        Fixture f = new Fixture();
        TreatmentCourse c = f.readyCourse();
        String id = c.getCourseId();
        ExternalServiceRequest accepted = f.system.requestPartnerService(id, "H1", "MRI scan");
        ExternalServiceRequest rejected = f.system.requestPartnerService(id, "H1", "CT scan");
        violation("adding the " + rejected.getStatus() + " request for 'CT scan' to the course",
                () -> c.addExternalRequest(rejected));
        CostEstimate e = f.system.estimateCost(id);
        satisfied("partner charges", "'MRI scan' " + accepted.getStatus() + " -> partnerCharges = " + money(e.getPartnerCharges()));
    }

    private static void ocl05() {
        header("OCL-05", "allergy check - an item must not conflict with the client's allergies (pre-condition, navigation)");
        Fixture f = new Fixture();
        TreatmentCourse c = f.system.openCourse("CL1", "P1");
        String id = c.getCourseId();
        f.system.reviewHistory("CL1");
        violation("adding 'Penicillin tablets' for a penicillin-allergic client",
                () -> f.system.addItem(id, new Medicine("M0", "Penicillin tablets", 4.0, 10)));
        f.system.addItem(id, new Medicine("M1", "Aspirin 75mg", 0.20, 60));
        satisfied("adding 'Aspirin 75mg'", "items on the course = " + c.getItems().size());
    }

    private static void ocl06() {
        header("OCL-06", "history must be reviewed before items are added (pre-condition, multiplicity Client - MedicalRecord)");
        Fixture f = new Fixture();
        TreatmentCourse c = f.system.openCourse("CL2", "P1");
        String id = c.getCourseId();
        violation("addItem() before reviewHistory()",
                () -> f.system.addItem(id, new Consultation("C2", "Check-up", 0.5, 100.0)));
        f.system.reviewHistory("CL2");
        f.system.addItem(id, new Consultation("C2", "Check-up", 0.5, 100.0));
        satisfied("addItem() after reviewHistory()", "items on the course = " + c.getItems().size());
    }

    private static void ocl07() {
        header("OCL-07", "a course needs at least one item to be estimated (pre-condition, multiplicity 1..*)");
        Fixture f = new Fixture();
        TreatmentCourse c = f.system.openCourse("CL1", "P1");
        String id = c.getCourseId();
        f.system.reviewHistory("CL1");
        violation("estimateCost() on a course with no items", () -> f.system.estimateCost(id));
        f.system.addItem(id, new Consultation("C1", "Cardiology consultation", 1.5, 120.0));
        CostEstimate e = f.system.estimateCost(id);
        satisfied("estimateCost() with one item", "estimate " + e.getEstimateId() + " = " + money(e.getTotal())
                + ", history size = " + c.getEstimateHistory().size());
    }

    private static void ocl08() {
        header("OCL-08", "practitioner roles and allocation (pre-condition, multiplicity 1 and 0..*)");
        Fixture f = new Fixture();
        violation("openCourse() with a Specialist (P2) as contact practitioner", () -> f.system.openCourse("CL1", "P2"));
        TreatmentCourse c = f.system.openCourse("CL1", "P1");
        String id = c.getCourseId();
        violation("allocateSpecialist() with the Contact Practitioner (P1)", () -> f.system.allocateSpecialist(id, "P1"));
        f.system.allocateSpecialist(id, "P2");
        violation("allocating the same specialist twice", () -> f.system.allocateSpecialist(id, "P2"));
        satisfied("allocating P2 once", "specialists on the course = " + c.getSpecialists().size());
    }

    private static void ocl09() {
        header("OCL-09", "a policy must belong to the course's client (pre-condition, navigation, multiplicity 0..1)");
        Fixture f = new Fixture();
        TreatmentCourse c = f.readyCourse();
        String id = c.getCourseId();
        f.system.estimateCost(id);
        violation("applying POL-2 (Aisha's policy) to Vivek's course", () -> f.system.applyInsurance(id, "POL-2"));
        f.system.applyInsurance(id, "POL-1");
        satisfied("applying POL-1", "course policy = " + c.getInsurancePolicy().getPolicyNumber());
    }

    private static void ocl10() {
        header("OCL-10", "amounts and quantities must not be negative (invariant)");
        violation("Medicine with a negative unit price", () -> new Medicine("M", "Test", -1.0, 1));
        violation("Medicine with quantity 0", () -> new Medicine("M", "Test", 1.0, 0));
        violation("Operation with a negative surgeon fee", () -> new Operation("O", "Test", 100.0, -5.0));
        satisfied("Medicine 0.20 x 60", "cost = " + money(new Medicine("M", "Test", 0.20, 60).calculateCost()));
    }

    private static void ocl11() {
        header("OCL-11", "cover must be between 0 and the total; coverage percent 0-100 (invariant)");
        violation("InsurancePolicy with coverage 120%", () -> new InsurancePolicy("P", new Insurer("I", "X"), 0.1, 120));
        CostEstimate e = new CostEstimate("E-1", 100.0, 0.0, 0.0);
        violation("applyCover(150) on a total of 100", () -> e.applyCover(150.0));
        e.applyCover(80.0);
        satisfied("applyCover(80) on a total of 100", "client pays " + money(e.getClientPayable()));
    }

    private static void ocl12() {
        header("OCL-12", "lifecycle rules - each operation is only allowed in certain statuses (pre-condition)");
        Fixture f = new Fixture();
        TreatmentCourse c = f.readyCourse();
        String id = c.getCourseId();
        violation("editPlan() on a DRAFT course", () -> f.system.editPlan(id, LocalDate.now().plusDays(60)));
        f.system.estimateCost(id);
        f.system.agreeEstimate(id);
        violation("addItem() on an ACTIVE course", () -> f.system.addItem(id, new Medicine("M1", "Aspirin 75mg", 0.2, 10)));
        violation("editPlan() with an end date before the start date",
                () -> f.system.editPlan(id, LocalDate.now().minusDays(1)));
        f.system.completeCourse(id, 2500.0);
        violation("cancelCourse() on a COMPLETED course", () -> f.system.cancelCourse(id));
        TreatmentCourse c2 = f.readyCourse();
        f.system.estimateCost(c2.getCourseId());
        f.system.agreeEstimate(c2.getCourseId());
        f.system.editPlan(c2.getCourseId(), LocalDate.now().plusDays(60));
        satisfied("editPlan() on an ACTIVE course", "planned end date = " + c2.getPlannedEndDate());
    }

    private static void ocl13() {
        header("OCL-13", "completing a course records status, date and final cost (pre- and post-condition)");
        Fixture f = new Fixture();
        TreatmentCourse c = f.readyCourse();
        String id = c.getCourseId();
        violation("completeCourse() on a DRAFT course", () -> f.system.completeCourse(id, 1000.0));
        f.system.estimateCost(id);
        f.system.agreeEstimate(id);
        f.system.completeCourse(id, 3100.0);
        satisfied("completeCourse(3100)", "status = " + c.getStatus() + ", completionDate = " + c.getCompletionDate()
                + ", finalCost = " + money(c.getFinalCost()) + ", final records saved = " + f.records.getSavedFinalRecords().size());
    }

    // ---- output helpers ----

    private static void header(String id, String text) {
        System.out.println("\n=== " + id + ": " + text + " ===");
    }

    private static void violation(String label, Runnable action) {
        try {
            action.run();
            missed++;
            System.out.println("  NOT DETECTED : " + label);
        } catch (RuntimeException e) {
            detected++;
            System.out.println("  Violation    : " + label);
            System.out.println("    -> " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static void satisfied(String label, String detail) {
        System.out.println("  Satisfied    : " + label + " -> " + detail);
    }

    private static String money(double v) {
        return String.format("%.2f AED", v);
    }
}
