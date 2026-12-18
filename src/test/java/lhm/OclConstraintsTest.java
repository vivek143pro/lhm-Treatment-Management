package lhm;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import lhm.domain.*;
import lhm.exception.AllergyConflictException;
import lhm.exception.BusinessRuleException;

/**
 * Tests derived from the OCL constraints OCL-01 to OCL-13 (Task 2). Every constraint has at least one test where the
 * rule is broken (the exception must carry the rule's ID) and one test where it is satisfied.
 */
@DisplayName("Tests derived from the OCL constraints")
class OclConstraintsTest {
    private TestFixture f;

    @BeforeEach
    void setUp() {
        f = new TestFixture();
    }

    /** Asserts that the action throws the given exception type and that the message names the OCL rule. */
    private static <T extends Throwable> T assertViolation(String oclId, Class<T> type, Executable action) {
        T ex = assertThrows(type, action);
        assertTrue(ex.getMessage().contains(oclId), "message should contain " + oclId + " but was: " + ex.getMessage());
        return ex;
    }

    @Nested
    @DisplayName("OCL-01 BR1: the estimate must be agreed before treatment starts")
    class Ocl01 {
        @Test
        @DisplayName("markAgreed() is rejected while the estimate is not agreed")
        void markAgreedRejectedWhenNotAgreed() {
            TreatmentCourse c = f.draftCourse();
            f.system.estimateCost(c.getCourseId());
            assertViolation("OCL-01", BusinessRuleException.class, c::markAgreed);
        }

        @Test
        @DisplayName("activate() is rejected on a DRAFT course")
        void activateRejectedOnDraft() {
            TreatmentCourse c = f.draftCourse();
            assertViolation("OCL-01", BusinessRuleException.class, c::activate);
        }

        @Test
        @DisplayName("agreeEstimate() is rejected when no estimate exists")
        void agreeRejectedWithoutEstimate() {
            TreatmentCourse c = f.draftCourse();
            assertViolation("OCL-01", BusinessRuleException.class, () -> f.system.agreeEstimate(c.getCourseId()));
        }

        @Test
        @DisplayName("agreeEstimate() is rejected when the estimate is out of date")
        void agreeRejectedWhenEstimateStale() {
            TreatmentCourse c = f.draftCourse();
            f.system.estimateCost(c.getCourseId());
            f.system.addItem(c.getCourseId(), new Medicine("M1", "Aspirin 75mg", 0.20, 60));
            assertViolation("OCL-01", BusinessRuleException.class, () -> f.system.agreeEstimate(c.getCourseId()));
        }

        @Test
        @DisplayName("agreeEstimate() on a current estimate activates the course")
        void agreeActivatesCourse() {
            TreatmentCourse c = f.activeCourse();
            assertEquals(CourseStatus.ACTIVE, c.getStatus());
            assertTrue(c.getLatestEstimate().isAgreed());
        }
    }

    @Nested
    @DisplayName("OCL-02 BR2: restarting adds a fee")
    class Ocl02 {
        @Test
        @DisplayName("restart is rejected on an ACTIVE course")
        void restartRejectedWhenActive() {
            TreatmentCourse c = f.activeCourse();
            assertViolation("OCL-02", BusinessRuleException.class, () -> f.system.restartCourse(c.getCourseId()));
        }

        @Test
        @DisplayName("restart after completion returns to DRAFT and adds the restart fee")
        void restartAddsFee() {
            TreatmentCourse c = f.activeCourse();
            f.system.completeCourse(c.getCourseId(), 2500.0);
            CostEstimate e = f.system.restartCourse(c.getCourseId());
            assertEquals(CourseStatus.DRAFT, c.getStatus());
            assertEquals(1, c.getRestartCount());
            assertEquals(TreatmentCourse.RESTART_FEE, e.getRestartFee(), 0.001);
            assertEquals(2580.0 + TreatmentCourse.RESTART_FEE, e.getTotal(), 0.001);
        }

        @Test
        @DisplayName("restart after cancellation is allowed and the new estimate is not agreed")
        void restartAfterCancel() {
            TreatmentCourse c = f.activeCourse();
            f.system.cancelCourse(c.getCourseId());
            CostEstimate e = f.system.restartCourse(c.getCourseId());
            assertEquals(CourseStatus.DRAFT, c.getStatus());
            assertFalse(e.isAgreed());
        }

        @Test
        @DisplayName("restart of a course with no items is rejected before any state changes")
        void restartWithoutItemsRejected() {
            TreatmentCourse c = f.system.openCourse("CL1", "P1");
            f.system.cancelCourse(c.getCourseId());
            assertViolation("OCL-07", BusinessRuleException.class, () -> f.system.restartCourse(c.getCourseId()));
            assertEquals(CourseStatus.CANCELLED, c.getStatus());
            assertEquals(0, c.getRestartCount());
        }

        @Test
        @DisplayName("a restarted course must be agreed again before it can be activated (BR1)")
        void restartedCourseNeedsNewAgreement() {
            TreatmentCourse c = f.activeCourse();
            f.system.cancelCourse(c.getCourseId());
            f.system.restartCourse(c.getCourseId());
            assertViolation("OCL-01", BusinessRuleException.class, c::activate);
            f.system.agreeEstimate(c.getCourseId());
            assertEquals(CourseStatus.ACTIVE, c.getStatus());
        }
    }

    @Nested
    @DisplayName("OCL-03 BR3: insurer surcharge = surchargeRate x base cost")
    class Ocl03 {
        @Test
        @DisplayName("surcharge is 10% of the base cost with POL-1")
        void surchargeIsRateTimesBase() {
            TreatmentCourse c = f.draftCourse();
            f.system.estimateCost(c.getCourseId());
            CostEstimate e = f.system.applyInsurance(c.getCourseId(), "POL-1");
            assertEquals(258.00, e.getInsuranceSurcharge(), 0.001);
            assertEquals(2838.00, e.getTotal(), 0.001);
        }

        @Test
        @DisplayName("without a policy the surcharge is zero")
        void noPolicyNoSurcharge() {
            TreatmentCourse c = f.draftCourse();
            CostEstimate e = f.system.estimateCost(c.getCourseId());
            assertEquals(0.0, e.getInsuranceSurcharge(), 0.001);
            assertEquals(2580.00, e.getTotal(), 0.001);
        }

        @Test
        @DisplayName("the insurer covers 80% of the total and the client pays the rest")
        void coverIsPercentOfTotal() {
            TreatmentCourse c = f.draftCourse();
            f.system.estimateCost(c.getCourseId());
            CostEstimate e = f.system.applyInsurance(c.getCourseId(), "POL-1");
            assertEquals(2270.40, e.getCoveredAmount(), 0.001);
            assertEquals(567.60, e.getClientPayable(), 0.001);
        }

        @Test
        @DisplayName("the surcharge stays applied after the plan is edited")
        void surchargeSurvivesEdit() {
            TreatmentCourse c = f.draftCourse();
            f.system.estimateCost(c.getCourseId());
            f.system.applyInsurance(c.getCourseId(), "POL-1");
            f.system.agreeEstimate(c.getCourseId());
            CostEstimate e = f.system.editPlan(c.getCourseId(), LocalDate.now().plusDays(45));
            assertEquals(258.00, e.getInsuranceSurcharge(), 0.001);
        }
    }

    @Nested
    @DisplayName("OCL-04 BR4: partner charges = sum of accepted requests")
    class Ocl04 {
        @Test
        @DisplayName("a rejected request cannot be added to a course")
        void rejectedRequestCannotBeAdded() {
            TreatmentCourse c = f.draftCourse();
            ExternalServiceRequest r = f.system.requestPartnerService(c.getCourseId(), "H1", "CT scan");
            assertEquals(ExternalServiceRequest.Status.REJECTED, r.getStatus());
            assertViolation("OCL-04", BusinessRuleException.class, () -> c.addExternalRequest(r));
        }

        @Test
        @DisplayName("a rejected request adds no charge to the estimate")
        void rejectedRequestNotCounted() {
            TreatmentCourse c = f.draftCourse();
            f.system.requestPartnerService(c.getCourseId(), "H1", "CT scan");
            assertEquals(0.0, f.system.estimateCost(c.getCourseId()).getPartnerCharges(), 0.001);
        }

        @Test
        @DisplayName("an accepted request adds the provider's charge")
        void acceptedRequestAddsCharge() {
            TreatmentCourse c = f.draftCourse();
            ExternalServiceRequest r = f.system.requestPartnerService(c.getCourseId(), "H1", "MRI scan");
            assertTrue(r.isAccepted());
            CostEstimate e = f.system.estimateCost(c.getCourseId());
            assertEquals(450.0, e.getPartnerCharges(), 0.001);
            assertEquals(2580.0 + 450.0, e.getTotal(), 0.001);
        }
    }

    @Nested
    @DisplayName("OCL-05 allergy check (navigation Course - Client - MedicalRecord)")
    class Ocl05 {
        @Test
        @DisplayName("an item containing an allergen is rejected (flow E1)")
        void allergicItemRejected() {
            TreatmentCourse c = f.system.openCourse("CL1", "P1");
            f.system.reviewHistory("CL1");
            AllergyConflictException ex = assertViolation("OCL-05", AllergyConflictException.class,
                    () -> f.system.addItem(c.getCourseId(), new Medicine("M0", "Penicillin tablets", 4.0, 10)));
            assertTrue(ex.getMessage().contains("Vivek Gubbala"));
            assertTrue(c.getItems().isEmpty());
        }

        @Test
        @DisplayName("the allergy check ignores upper and lower case")
        void allergyCheckIgnoresCase() {
            TreatmentCourse c = f.system.openCourse("CL1", "P1");
            f.system.reviewHistory("CL1");
            assertViolation("OCL-05", AllergyConflictException.class,
                    () -> f.system.addItem(c.getCourseId(), new Medicine("M0", "PENICILLIN V", 4.0, 10)));
        }

        @Test
        @DisplayName("a safe item is accepted")
        void safeItemAccepted() {
            TreatmentCourse c = f.system.openCourse("CL1", "P1");
            f.system.reviewHistory("CL1");
            f.system.addItem(c.getCourseId(), new Medicine("M1", "Aspirin 75mg", 0.20, 60));
            assertEquals(1, c.getItems().size());
        }

        @Test
        @DisplayName("the same item is accepted for a client without allergies")
        void sameItemOkForOtherClient() {
            TreatmentCourse c = f.system.openCourse("CL2", "P1");
            f.system.reviewHistory("CL2");
            f.system.addItem(c.getCourseId(), new Medicine("M0", "Penicillin tablets", 4.0, 10));
            assertEquals(1, c.getItems().size());
        }
    }

    @Nested
    @DisplayName("OCL-06 history must be reviewed first (multiplicity Client - MedicalRecord)")
    class Ocl06 {
        @Test
        @DisplayName("addItem() before reviewHistory() is rejected")
        void addItemBeforeReviewRejected() {
            TreatmentCourse c = f.system.openCourse("CL2", "P1");
            assertViolation("OCL-06", BusinessRuleException.class,
                    () -> f.system.addItem(c.getCourseId(), TestFixture.consultation()));
        }

        @Test
        @DisplayName("addItem() after reviewHistory() is accepted")
        void addItemAfterReviewAccepted() {
            TreatmentCourse c = f.system.openCourse("CL2", "P1");
            f.system.reviewHistory("CL2");
            f.system.addItem(c.getCourseId(), TestFixture.consultation());
            assertEquals(1, c.getItems().size());
        }

        @Test
        @DisplayName("an unverified record (flow E3) still counts as a loaded record")
        void unverifiedRecordIsEnough() {
            f.records.setAvailable(false);
            TreatmentCourse c = f.system.openCourse("CL1", "P1");
            MedicalRecord r = f.system.reviewHistory("CL1");
            assertFalse(r.isVerified());
            f.system.addItem(c.getCourseId(), TestFixture.consultation());
            assertEquals(1, c.getItems().size());
        }
    }

    @Nested
    @DisplayName("OCL-07 at least one item before estimating (multiplicity 1..*)")
    class Ocl07 {
        @Test
        @DisplayName("estimateCost() on a course with no items is rejected")
        void estimateWithoutItemsRejected() {
            TreatmentCourse c = f.system.openCourse("CL1", "P1");
            assertViolation("OCL-07", BusinessRuleException.class, () -> f.system.estimateCost(c.getCourseId()));
        }

        @Test
        @DisplayName("each estimate is added to the history")
        void historyGrows() {
            TreatmentCourse c = f.draftCourse();
            f.system.estimateCost(c.getCourseId());
            f.system.estimateCost(c.getCourseId());
            assertEquals(2, c.getEstimateHistory().size());
            assertEquals("C-001-E2", c.getLatestEstimate().getEstimateId());
        }
    }

    @Nested
    @DisplayName("OCL-08 practitioner roles and allocation (multiplicity 1 and 0..*)")
    class Ocl08 {
        @Test
        @DisplayName("a Specialist cannot open a course")
        void specialistCannotOpenCourse() {
            assertViolation("OCL-08", BusinessRuleException.class, () -> f.system.openCourse("CL1", "P2"));
        }

        @Test
        @DisplayName("the Contact Practitioner cannot be allocated as a specialist")
        void contactCannotBeAllocated() {
            TreatmentCourse c = f.system.openCourse("CL1", "P1");
            assertViolation("OCL-08", BusinessRuleException.class, () -> f.system.allocateSpecialist(c.getCourseId(), "P1"));
        }

        @Test
        @DisplayName("the same specialist cannot be allocated twice")
        void duplicateSpecialistRejected() {
            TreatmentCourse c = f.system.openCourse("CL1", "P1");
            f.system.allocateSpecialist(c.getCourseId(), "P2");
            assertViolation("OCL-08", BusinessRuleException.class, () -> f.system.allocateSpecialist(c.getCourseId(), "P2"));
            assertEquals(1, c.getSpecialists().size());
        }

        @Test
        @DisplayName("a specialist is allocated once and the contact practitioner is kept")
        void specialistAllocated() {
            TreatmentCourse c = f.system.openCourse("CL1", "P1");
            f.system.allocateSpecialist(c.getCourseId(), "P2");
            assertEquals(1, c.getSpecialists().size());
            assertSame(f.contact, c.getContactPractitioner());
        }
    }

    @Nested
    @DisplayName("OCL-09 a policy must belong to the course's client (navigation, multiplicity 0..1)")
    class Ocl09 {
        @Test
        @DisplayName("another client's policy is rejected")
        void otherClientsPolicyRejected() {
            TreatmentCourse c = f.draftCourse();
            f.system.estimateCost(c.getCourseId());
            assertViolation("OCL-09", BusinessRuleException.class, () -> f.system.applyInsurance(c.getCourseId(), "POL-2"));
            assertNull(c.getInsurancePolicy());
        }

        @Test
        @DisplayName("setInsurancePolicy() itself rejects a policy that is not the client's")
        void courseChecksPolicyOwner() {
            TreatmentCourse c = f.draftCourse();
            assertViolation("OCL-09", BusinessRuleException.class, () -> c.setInsurancePolicy(f.policyAisha));
        }

        @Test
        @DisplayName("the client's own policy is accepted")
        void ownPolicyAccepted() {
            TreatmentCourse c = f.draftCourse();
            f.system.estimateCost(c.getCourseId());
            f.system.applyInsurance(c.getCourseId(), "POL-1");
            assertSame(f.policyVivek, c.getInsurancePolicy());
        }
    }

    @Nested
    @DisplayName("OCL-10 amounts and quantities must not be negative (invariant)")
    class Ocl10 {
        @Test
        @DisplayName("a negative unit price is rejected")
        void negativePriceRejected() {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> new Medicine("M", "Test", -1.0, 1));
            assertTrue(ex.getMessage().contains("OCL-10"));
        }

        @Test
        @DisplayName("quantity 0 is rejected")
        void zeroQuantityRejected() {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> new Medicine("M", "Test", 1.0, 0));
            assertTrue(ex.getMessage().contains("OCL-10"));
        }

        @Test
        @DisplayName("a negative operation fee is rejected")
        void negativeFeeRejected() {
            assertThrows(IllegalArgumentException.class, () -> new Operation("O", "Test", 100.0, -5.0));
        }

        @Test
        @DisplayName("a negative surcharge is rejected")
        void negativeSurchargeRejected() {
            CostEstimate e = new CostEstimate("E-1", 100.0, 0.0, 0.0);
            assertThrows(IllegalArgumentException.class, () -> e.addSurcharge(-1.0));
        }

        @Test
        @DisplayName("zero amounts are valid (boundary)")
        void zeroIsValid() {
            assertDoesNotThrow(() -> new Operation("O", "Free check", 0.0, 0.0));
        }
    }

    @Nested
    @DisplayName("OCL-11 cover between 0 and the total; coverage percent 0-100 (invariant)")
    class Ocl11 {
        @Test
        @DisplayName("cover above the total is rejected")
        void coverAboveTotalRejected() {
            CostEstimate e = new CostEstimate("E-1", 100.0, 0.0, 0.0);
            assertViolation("OCL-11", BusinessRuleException.class, () -> e.applyCover(150.0));
        }

        @Test
        @DisplayName("cover equal to the total (100%) is accepted (boundary)")
        void fullCoverAccepted() {
            CostEstimate e = new CostEstimate("E-1", 100.0, 0.0, 0.0);
            e.applyCover(100.0);
            assertEquals(0.0, e.getClientPayable(), 0.001);
        }

        @Test
        @DisplayName("a coverage percent above 100 is rejected")
        void coverageOver100Rejected() {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> new InsurancePolicy("P", f.insurer, 0.1, 120));
            assertTrue(ex.getMessage().contains("OCL-11"));
        }

        @Test
        @DisplayName("a negative coverage percent is rejected")
        void negativeCoverageRejected() {
            assertThrows(IllegalArgumentException.class, () -> new InsurancePolicy("P", f.insurer, 0.1, -1));
        }

        @Test
        @DisplayName("a policy with 100% cover gives an estimate the client pays nothing for")
        void fullPolicyCoversEverything() {
            f.vivek.addPolicy(new InsurancePolicy("POL-FULL", f.insurer, 0.0, 100));
            TreatmentCourse c = f.draftCourse();
            f.system.estimateCost(c.getCourseId());
            CostEstimate e = f.system.applyInsurance(c.getCourseId(), "POL-FULL");
            assertEquals(0.0, e.getClientPayable(), 0.01);
        }
    }

    @Nested
    @DisplayName("OCL-12 lifecycle: each operation is only allowed in certain statuses")
    class Ocl12 {
        @Test
        @DisplayName("editPlan() on a DRAFT course is rejected")
        void editPlanRejectedOnDraft() {
            TreatmentCourse c = f.draftCourse();
            assertViolation("OCL-12", BusinessRuleException.class,
                    () -> f.system.editPlan(c.getCourseId(), LocalDate.now().plusDays(60)));
        }

        @Test
        @DisplayName("addItem() on an ACTIVE course is rejected")
        void addItemRejectedOnActive() {
            TreatmentCourse c = f.activeCourse();
            assertViolation("OCL-12", BusinessRuleException.class,
                    () -> f.system.addItem(c.getCourseId(), new Medicine("M1", "Aspirin 75mg", 0.2, 10)));
        }

        @Test
        @DisplayName("an end date before the start date is rejected")
        void endDateBeforeStartRejected() {
            TreatmentCourse c = f.activeCourse();
            assertViolation("OCL-12", BusinessRuleException.class,
                    () -> f.system.editPlan(c.getCourseId(), LocalDate.now().minusDays(1)));
        }

        @Test
        @DisplayName("an end date equal to the start date is accepted (boundary)")
        void endDateEqualToStartAccepted() {
            TreatmentCourse c = f.activeCourse();
            f.system.editPlan(c.getCourseId(), c.getStartDate());
            assertEquals(c.getStartDate(), c.getPlannedEndDate());
        }

        @Test
        @DisplayName("cancelCourse() on a COMPLETED course is rejected")
        void cancelRejectedOnCompleted() {
            TreatmentCourse c = f.activeCourse();
            f.system.completeCourse(c.getCourseId(), 2500.0);
            assertViolation("OCL-12", BusinessRuleException.class, () -> f.system.cancelCourse(c.getCourseId()));
        }

        @Test
        @DisplayName("editPlan() on an ACTIVE course sets the new end date")
        void editPlanWorksOnActive() {
            TreatmentCourse c = f.activeCourse();
            LocalDate newEnd = LocalDate.now().plusDays(60);
            f.system.editPlan(c.getCourseId(), newEnd);
            assertEquals(newEnd, c.getPlannedEndDate());
        }

        @Test
        @DisplayName("cancelCourse() on a DRAFT course is allowed (flow E2)")
        void cancelDraftWorks() {
            TreatmentCourse c = f.draftCourse();
            f.system.cancelCourse(c.getCourseId());
            assertEquals(CourseStatus.CANCELLED, c.getStatus());
        }
    }

    @Nested
    @DisplayName("OCL-13 completing a course records status, date and final cost")
    class Ocl13 {
        @Test
        @DisplayName("completeCourse() on a DRAFT course is rejected")
        void completeRejectedOnDraft() {
            TreatmentCourse c = f.draftCourse();
            assertViolation("OCL-13", BusinessRuleException.class, () -> f.system.completeCourse(c.getCourseId(), 1000.0));
        }

        @Test
        @DisplayName("completeCourse() records status, completion date, final cost and the final record")
        void completeRecordsEverything() {
            TreatmentCourse c = f.activeCourse();
            f.system.completeCourse(c.getCourseId(), 3100.0);
            assertEquals(CourseStatus.COMPLETED, c.getStatus());
            assertEquals(LocalDate.now(), c.getCompletionDate());
            assertEquals(3100.0, c.getFinalCost(), 0.001);
            assertEquals(1, f.records.getSavedFinalRecords().size());
        }

        @Test
        @DisplayName("a negative final cost is rejected")
        void negativeFinalCostRejected() {
            TreatmentCourse c = f.activeCourse();
            assertThrows(IllegalArgumentException.class, () -> f.system.completeCourse(c.getCourseId(), -1.0));
            assertEquals(CourseStatus.ACTIVE, c.getStatus());
        }

        @Test
        @DisplayName("a final cost of zero is accepted (boundary)")
        void zeroFinalCostAccepted() {
            TreatmentCourse c = f.activeCourse();
            f.system.completeCourse(c.getCourseId(), 0.0);
            assertEquals(CourseStatus.COMPLETED, c.getStatus());
        }
    }
}
