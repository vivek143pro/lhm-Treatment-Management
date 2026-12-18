package lhm;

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
 * Seed data shared by all tests. A new fixture is built before every test, so tests never depend on each other.
 *
 * Clients:        CL1 Vivek Gubbala (email, penicillin allergy, policy POL-1: 10% surcharge, 80% cover)
 *                 CL2 Aisha Adil (SMS, no allergies, policy POL-2: 5% surcharge, 50% cover)
 * Practitioners:  P1 Suresh Rao (Contact Practitioner, email), P2 Nagaraju Gubbala (Specialist, push)
 * Partner:        H1 City Imaging Centre (offers "MRI scan" at 450.00)
 */
public class TestFixture {
    public final EmailChannel email = new EmailChannel("smtp.lhm.example");
    public final SmsChannel sms = new SmsChannel("LHM");
    public final PushChannel push = new PushChannel("lhm-app");

    public final InMemoryRecordsGateway records = new InMemoryRecordsGateway();
    public final Insurer insurer = new Insurer("INS1", "SafeLife");
    public final InsurancePolicy policyVivek = new InsurancePolicy("POL-1", insurer, 0.10, 80);
    public final InsurancePolicy policyAisha = new InsurancePolicy("POL-2", insurer, 0.05, 50);

    public final Client vivek = new Client("CL1", "Vivek Gubbala", "vivek.gubbala@example.com", "+971501234567", email);
    public final Client aisha = new Client("CL2", "Aisha Adil", "aisha.adil@example.com", "+971521234567", sms);
    public final ContactPractitioner contact =
            new ContactPractitioner("P1", "Suresh Rao", "suresh.rao@lhm.example", email, "Cardiology");
    public final Specialist surgeon =
            new Specialist("P2", "Nagaraju Gubbala", "nagaraju.gubbala@lhm.example", push, "Surgeon");
    public final PartnerHospital partner = new PartnerHospital("H1", "City Imaging Centre", Map.of("MRI scan", 450.0));

    public final ITreatmentCourseService system;

    public TestFixture() {
        vivek.addPolicy(policyVivek);
        aisha.addPolicy(policyAisha);
        records.addRecord("CL1", new MedicalRecord("MR-1", List.of("Penicillin"), "Hypertension, 2023 check-up"));
        records.addRecord("CL2", new MedicalRecord("MR-2", List.of(), "No significant history"));
        system = new TreatmentManagementSystem(records, List.of(vivek, aisha), List.of(contact, surgeon), List.of(partner));
    }

    /** Items used by most tests: consultation 1.5 h x 120 = 180.00 and operation 900 + 1500 = 2400.00 (base cost 2580.00). */
    public static Consultation consultation() { return new Consultation("C1", "Cardiology consultation", 1.5, 120.0); }
    public static Operation operation() { return new Operation("O1", "Angioplasty", 900.0, 1500.0); }

    /** Vivek's course: opened, history reviewed, consultation and operation added. Status DRAFT, no estimate yet. */
    public TreatmentCourse draftCourse() {
        TreatmentCourse course = system.openCourse("CL1", "P1");
        system.reviewHistory("CL1");
        system.addItem(course.getCourseId(), consultation());
        system.addItem(course.getCourseId(), operation());
        return course;
    }

    /** Vivek's course after estimateCost() and agreeEstimate(): status ACTIVE. */
    public TreatmentCourse activeCourse() {
        TreatmentCourse course = draftCourse();
        system.estimateCost(course.getCourseId());
        system.agreeEstimate(course.getCourseId());
        return course;
    }
}
