package lhm;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lhm.domain.*;
import lhm.exception.AllergyConflictException;
import lhm.gateway.InMemoryRecordsGateway;
import lhm.notification.*;
import lhm.service.ITreatmentCourseService;
import lhm.service.TreatmentManagementSystem;

/** Console demo: runs the main scenario plus the edit, restart, insurance and partner flows with seed data. */
public class Main {

    public static void main(String[] args) {
        // Channels (Bridge implementors)
        EmailChannel email = new EmailChannel("smtp.lhm.example");
        SmsChannel sms = new SmsChannel("LHM");
        PushChannel push = new PushChannel("lhm-app");

        // Seed data
        Client vivek = new Client("CL1", "Vivek Gubbala", "vivek.gubbala@example.com", "+971501234567", email);
        Client aisha = new Client("CL2", "Aisha Adil", "aisha.adil@example.com", "+971521234567", sms);
        Insurer insurer = new Insurer("INS1", "SafeLife");
        vivek.addPolicy(new InsurancePolicy("POL-1", insurer, 0.10, 80));

        ContactPractitioner contact = new ContactPractitioner("P1", "Suresh Rao", "suresh.rao@lhm.example", email, "Cardiology");
        Specialist surgeon = new Specialist("P2", "Nagaraju Gubbala", "nagaraju.gubbala@lhm.example", push, "Surgeon");
        PartnerHospital partner = new PartnerHospital("H1", "City Imaging Centre", Map.of("MRI scan", 450.0));

        InMemoryRecordsGateway records = new InMemoryRecordsGateway();
        records.addRecord("CL1", new MedicalRecord("MR-1", List.of("Penicillin"), "Hypertension, 2023 check-up"));
        records.addRecord("CL2", new MedicalRecord("MR-2", List.of(), "No significant history"));

        ITreatmentCourseService system = new TreatmentManagementSystem(
                records, List.of(vivek, aisha), List.of(contact, surgeon), List.of(partner));

        System.out.println("=== Main scenario (Vivek, insured) ===");
        TreatmentCourse course = system.openCourse("CL1", "P1");
        String id = course.getCourseId();
        System.out.println("Opened " + id + " status " + course.getStatus());

        MedicalRecord record = system.reviewHistory("CL1");
        System.out.println("Allergies: " + record.getAllergies());

        try {
            system.addItem(id, new Medicine("M0", "Penicillin tablets", 4.0, 10));
        } catch (AllergyConflictException e) {
            System.out.println("E1 -> " + e.getMessage());
        }
        system.addItem(id, new Consultation("C1", "Cardiology consultation", 1.5, 120.0));
        system.addItem(id, new Operation("O1", "Angioplasty", 900.0, 1500.0));
        system.addItem(id, new Vaccination("V1", "Flu vaccination", "Flu 2026", 25.0));
        system.addItem(id, new Medicine("M1", "Aspirin 75mg", 0.20, 60));
        system.allocateSpecialist(id, "P2");

        CostEstimate estimate = system.estimateCost(id);
        System.out.printf("Estimate %s total AED %.2f%n", estimate.getEstimateId(), estimate.getTotal());

        ExternalServiceRequest mri = system.requestPartnerService(id, "H1", "MRI scan");
        System.out.println("Partner request " + mri.getRequestId() + ": " + mri.getStatus());
        system.estimateCost(id);

        estimate = system.applyInsurance(id, "POL-1");
        contact.presentEstimate(estimate);

        system.agreeEstimate(id);
        System.out.println("After agreement status " + course.getStatus() + " (AGREED -> ACTIVE happens inside agreeEstimate)");

        estimate = system.editPlan(id, LocalDate.now().plusDays(45));
        System.out.printf("Plan edited, new total AED %.2f%n", estimate.getTotal());
        system.agreeEstimate(id);

        system.completeCourse(id, 3100.0);
        System.out.println("Completed on " + course.getCompletionDate() + ", final cost AED " + course.getFinalCost());

        estimate = system.restartCourse(id);
        System.out.printf("Restarted with fee, status %s, total AED %.2f%n", course.getStatus(), estimate.getTotal());

        System.out.println("\n=== Declined estimate (Aisha, E2) ===");
        TreatmentCourse draft = system.openCourse("CL2", "P1");
        system.reviewHistory("CL2");
        system.addItem(draft.getCourseId(), new Consultation("C2", "Check-up", 0.5, 100.0));
        system.estimateCost(draft.getCourseId());
        system.cancelCourse(draft.getCourseId());
        System.out.println("Status " + draft.getStatus());

        System.out.println("\n=== Notifications delivered ===");
        email.getSentMessages().forEach(m -> System.out.println("EMAIL " + m));
        sms.getSentMessages().forEach(m -> System.out.println("SMS   " + m));
        push.getSentMessages().forEach(m -> System.out.println("PUSH  " + m));
    }
}
