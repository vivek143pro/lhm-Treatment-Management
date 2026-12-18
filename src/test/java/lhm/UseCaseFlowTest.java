package lhm;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import lhm.domain.*;
import lhm.exception.BusinessRuleException;
import lhm.exception.EntityNotFoundException;
import lhm.exception.RecordsUnavailableException;
import lhm.service.ITreatmentCourseService;
import lhm.service.TreatmentManagementSystem;

/** Tests of the Manage Treatment Course use case from A1: main scenario, alternative flows A1-A5, exception flows E1-E4. */
@DisplayName("Use case: Manage Treatment Course")
class UseCaseFlowTest {
    private TestFixture f;

    @BeforeEach
    void setUp() {
        f = new TestFixture();
    }

    @Test
    @DisplayName("Main scenario, steps 1 to 9: open, history, items, specialist, estimate, agree, activate, complete")
    void mainScenario() {
        TreatmentCourse c = f.system.openCourse("CL1", "P1");                      // step 1
        assertEquals(CourseStatus.DRAFT, c.getStatus());
        MedicalRecord record = f.system.reviewHistory("CL1");                       // step 2
        assertTrue(record.isVerified());
        assertEquals("Penicillin", record.getAllergies().get(0));
        f.system.addItem(c.getCourseId(), TestFixture.consultation());              // step 3
        f.system.addItem(c.getCourseId(), TestFixture.operation());
        f.system.allocateSpecialist(c.getCourseId(), "P2");                         // step 4
        CostEstimate e = f.system.estimateCost(c.getCourseId());                    // step 5
        assertEquals(2580.0, e.getTotal(), 0.001);
        f.system.agreeEstimate(c.getCourseId());                                    // steps 6 and 7
        assertEquals(CourseStatus.ACTIVE, c.getStatus());
        assertTrue(e.isAgreed());
        f.system.completeCourse(c.getCourseId(), 2600.0);                           // step 9
        assertEquals(CourseStatus.COMPLETED, c.getStatus());
        assertEquals(2600.0, c.getFinalCost(), 0.001);
        assertEquals(1, f.records.getSavedFinalRecords().size());
    }

    @Test
    @DisplayName("Step 7: activation notifies the client, the contact practitioner and each specialist")
    void activationNotifiesEveryone() {
        TreatmentCourse c = f.draftCourse();
        f.system.allocateSpecialist(c.getCourseId(), "P2");
        f.system.estimateCost(c.getCourseId());
        f.system.agreeEstimate(c.getCourseId());
        assertEquals(2, f.email.getSentMessages().size());   // Vivek and Suresh Rao
        assertEquals(1, f.push.getSentMessages().size());    // Nagaraju Gubbala
        assertTrue(f.email.getSentMessages().get(0).startsWith("vivek.gubbala@example.com"));
        assertTrue(f.push.getSentMessages().get(0).contains("is now active"));
    }

    @Test
    @DisplayName("A1 edit plan: new end date, new estimate, plan-changed notification")
    void alternativeFlowA1EditPlan() {
        TreatmentCourse c = f.activeCourse();
        int before = f.email.getSentMessages().size();
        LocalDate newEnd = LocalDate.now().plusDays(45);
        CostEstimate e = f.system.editPlan(c.getCourseId(), newEnd);
        assertEquals(newEnd, c.getPlannedEndDate());
        assertEquals(2, c.getEstimateHistory().size());
        assertFalse(e.isAgreed());
        assertEquals(before + 2, f.email.getSentMessages().size());
        assertTrue(f.email.getSentMessages().get(before).contains("has changed"));
        assertTrue(f.email.getSentMessages().get(before).contains(newEnd.toString()));
    }

    @Test
    @DisplayName("A2 cancel: status CANCELLED and cancelled notification with a reason")
    void alternativeFlowA2Cancel() {
        TreatmentCourse c = f.activeCourse();
        f.system.cancelCourse(c.getCourseId());
        assertEquals(CourseStatus.CANCELLED, c.getStatus());
        String last = f.email.getSentMessages().get(f.email.getSentMessages().size() - 1);
        assertTrue(last.contains("has been cancelled"));
        assertTrue(last.contains("Reason:"));
    }

    @Test
    @DisplayName("A3 restart: fee added, back to DRAFT, agreement needed again, then ACTIVE")
    void alternativeFlowA3Restart() {
        TreatmentCourse c = f.activeCourse();
        f.system.completeCourse(c.getCourseId(), 2500.0);
        CostEstimate e = f.system.restartCourse(c.getCourseId());
        assertEquals(CourseStatus.DRAFT, c.getStatus());
        assertEquals(2680.0, e.getTotal(), 0.001);
        assertNull(c.getCompletionDate());
        f.system.agreeEstimate(c.getCourseId());
        assertEquals(CourseStatus.ACTIVE, c.getStatus());
    }

    @Test
    @DisplayName("A4 insurance: the insurer confirms cover, surcharge and cover are applied")
    void alternativeFlowA4Insurance() {
        TreatmentCourse c = f.draftCourse();
        f.system.estimateCost(c.getCourseId());
        CostEstimate e = f.system.applyInsurance(c.getCourseId(), "POL-1");
        assertSame(f.policyVivek, c.getInsurancePolicy());
        assertEquals(2838.0, e.getTotal(), 0.001);
        assertEquals(567.60, e.getClientPayable(), 0.001);
    }

    @Test
    @DisplayName("A5 partner hospital: the provider's charge is added to the estimate")
    void alternativeFlowA5PartnerHospital() {
        TreatmentCourse c = f.draftCourse();
        f.system.requestPartnerService(c.getCourseId(), "H1", "MRI scan");
        assertEquals(3030.0, f.system.estimateCost(c.getCourseId()).getTotal(), 0.001);
    }

    @Test
    @DisplayName("E1 allergy conflict: the practitioner revises the items and continues")
    void exceptionFlowE1AllergyThenRevise() {
        TreatmentCourse c = f.system.openCourse("CL1", "P1");
        f.system.reviewHistory("CL1");
        assertThrows(BusinessRuleException.class,
                () -> f.system.addItem(c.getCourseId(), new Medicine("M0", "Penicillin tablets", 4.0, 10)));
        f.system.addItem(c.getCourseId(), new Medicine("M1", "Aspirin 75mg", 0.20, 60));
        assertEquals(12.0, f.system.estimateCost(c.getCourseId()).getTotal(), 0.001);
    }

    @Test
    @DisplayName("E2 estimate declined: the course is closed without ever being activated")
    void exceptionFlowE2EstimateDeclined() {
        TreatmentCourse c = f.draftCourse();
        f.system.estimateCost(c.getCourseId());
        f.system.cancelCourse(c.getCourseId());
        assertEquals(CourseStatus.CANCELLED, c.getStatus());
        assertFalse(c.getLatestEstimate().isAgreed());
    }

    @Test
    @DisplayName("E3 Records System unavailable: history is marked unverified and the flow continues")
    void exceptionFlowE3RecordsUnavailable() {
        f.records.setAvailable(false);
        MedicalRecord r = f.system.reviewHistory("CL1");
        assertFalse(r.isVerified());
        assertTrue(r.getAllergies().isEmpty());
        assertSame(r, f.vivek.getMedicalRecord());
    }

    @Test
    @DisplayName("E3 (limit): completing a course while the Records System is down throws after the status has changed")
    void completeWhileRecordsDownThrows() {
        TreatmentCourse c = f.activeCourse();
        f.records.setAvailable(false);
        assertThrows(RecordsUnavailableException.class, () -> f.system.completeCourse(c.getCourseId(), 2500.0));
        assertEquals(CourseStatus.COMPLETED, c.getStatus());   // known limitation, see the reflection in the report
        assertTrue(f.records.getSavedFinalRecords().isEmpty());
    }

    @Test
    @DisplayName("E4 insurer rejects cover: the client pays the full cost")
    void exceptionFlowE4InsurerRejectsCover() {
        f.vivek.addPolicy(new InsurancePolicy("POL-NONE", f.insurer, 0.10, 0));
        TreatmentCourse c = f.draftCourse();
        CostEstimate before = f.system.estimateCost(c.getCourseId());
        CostEstimate after = f.system.applyInsurance(c.getCourseId(), "POL-NONE");
        assertSame(before, after);
        assertNull(c.getInsurancePolicy());
        assertEquals(after.getTotal(), after.getClientPayable(), 0.001);
        assertEquals(1, c.getEstimateHistory().size());
    }

    @Test
    @DisplayName("Unknown ids are reported with EntityNotFoundException")
    void unknownIdsRejected() {
        assertThrows(EntityNotFoundException.class, () -> f.system.openCourse("CL9", "P1"));
        assertThrows(EntityNotFoundException.class, () -> f.system.openCourse("CL1", "P9"));
        assertThrows(EntityNotFoundException.class, () -> f.system.estimateCost("C-999"));
        TreatmentCourse c = f.system.openCourse("CL1", "P1");
        assertThrows(EntityNotFoundException.class, () -> f.system.requestPartnerService(c.getCourseId(), "H9", "MRI scan"));
    }

    @Test
    @DisplayName("Facade contract: TreatmentManagementSystem exposes exactly the 13 methods of ITreatmentCourseService")
    void facadeHasThirteenMethods() {
        Set<String> expected = Set.of("openCourse", "reviewHistory", "addItem", "allocateSpecialist", "estimateCost",
                "agreeEstimate", "applyInsurance", "requestPartnerService", "editPlan", "cancelCourse",
                "restartCourse", "completeCourse", "notifyParties");
        Set<String> interfaceMethods = Arrays.stream(ITreatmentCourseService.class.getDeclaredMethods())
                .map(Method::getName).collect(Collectors.toSet());
        Set<String> publicMethods = Arrays.stream(TreatmentManagementSystem.class.getDeclaredMethods())
                .filter(m -> java.lang.reflect.Modifier.isPublic(m.getModifiers()))
                .map(Method::getName).collect(Collectors.toSet());
        assertEquals(expected, interfaceMethods);
        assertEquals(expected, publicMethods);
        assertTrue(f.system instanceof ITreatmentCourseService);
    }
}
