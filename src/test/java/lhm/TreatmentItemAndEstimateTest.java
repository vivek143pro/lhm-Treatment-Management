package lhm;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import lhm.domain.*;

/** Unit tests of the cost rules: polymorphic item costs and the CostEstimate breakdown. */
@DisplayName("Cost rules")
class TreatmentItemAndEstimateTest {

    @Test
    @DisplayName("Operation cost = theatre fee + surgeon fee")
    void operationCost() {
        assertEquals(2400.0, new Operation("O1", "Angioplasty", 900.0, 1500.0).calculateCost(), 0.001);
    }

    @Test
    @DisplayName("Consultation cost = hours x hourly rate")
    void consultationCost() {
        assertEquals(180.0, new Consultation("C1", "Consultation", 1.5, 120.0).calculateCost(), 0.001);
    }

    @Test
    @DisplayName("Vaccination cost = dose cost")
    void vaccinationCost() {
        assertEquals(25.0, new Vaccination("V1", "Flu vaccination", "Flu 2026", 25.0).calculateCost(), 0.001);
    }

    @Test
    @DisplayName("Medicine cost = unit price x quantity")
    void medicineCost() {
        assertEquals(12.0, new Medicine("M1", "Aspirin 75mg", 0.20, 60).calculateCost(), 0.001);
    }

    @Test
    @DisplayName("Polymorphism: a list of TreatmentItem references sums the different formulas")
    void polymorphicTotal() {
        List<TreatmentItem> items = List.of(
                new Operation("O1", "Angioplasty", 900.0, 1500.0),
                new Consultation("C1", "Consultation", 1.5, 120.0),
                new Vaccination("V1", "Flu vaccination", "Flu 2026", 25.0),
                new Medicine("M1", "Aspirin 75mg", 0.20, 60));
        double total = 0;
        for (TreatmentItem item : items) {
            total += item.calculateCost();
        }
        assertEquals(2617.0, total, 0.001);
    }

    @Test
    @DisplayName("Blank id or name is rejected")
    void blankNameRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Medicine(" ", "Aspirin", 1.0, 1));
        assertThrows(IllegalArgumentException.class, () -> new Medicine("M1", "", 1.0, 1));
    }

    @Test
    @DisplayName("CostEstimate total = base + surcharge + partner charges + restart fee")
    void estimateTotal() {
        CostEstimate e = new CostEstimate("E-1", 1000.0, 450.0, 100.0);
        e.addSurcharge(100.0);
        assertEquals(1650.0, e.getTotal(), 0.001);
    }

    @Test
    @DisplayName("Surcharges add up")
    void surchargesAccumulate() {
        CostEstimate e = new CostEstimate("E-1", 1000.0, 0.0, 0.0);
        e.addSurcharge(50.0);
        e.addSurcharge(25.0);
        assertEquals(75.0, e.getInsuranceSurcharge(), 0.001);
    }

    @Test
    @DisplayName("The client pays the total minus the cover")
    void clientPayable() {
        CostEstimate e = new CostEstimate("E-1", 1000.0, 0.0, 0.0);
        e.applyCover(800.0);
        assertEquals(200.0, e.getClientPayable(), 0.001);
    }

    @Test
    @DisplayName("A new estimate is not agreed; agree() marks it agreed")
    void agreeFlag() {
        CostEstimate e = new CostEstimate("E-1", 1000.0, 0.0, 0.0);
        assertFalse(e.isAgreed());
        e.agree();
        assertTrue(e.isAgreed());
    }

    @Test
    @DisplayName("Policy: surcharge = rate x base, cover = percent x total")
    void policyCalculations() {
        InsurancePolicy p = new InsurancePolicy("P1", new Insurer("I1", "SafeLife"), 0.10, 80);
        CostEstimate e = new CostEstimate("E-1", 1000.0, 0.0, 0.0);
        assertEquals(100.0, p.getSurcharge(e), 0.001);
        assertEquals(800.0, p.calculateCover(e), 0.001);
    }

    @Test
    @DisplayName("Insurer confirms cover only for its own policy with some coverage")
    void insurerConfirmCover() {
        Insurer safe = new Insurer("I1", "SafeLife");
        Insurer other = new Insurer("I2", "OtherCo");
        CostEstimate e = new CostEstimate("E-1", 1000.0, 0.0, 0.0);
        assertTrue(safe.confirmCover(new InsurancePolicy("P1", safe, 0.1, 80), e));
        assertFalse(safe.confirmCover(new InsurancePolicy("P2", other, 0.1, 80), e));
        assertFalse(safe.confirmCover(new InsurancePolicy("P3", safe, 0.1, 0), e));
    }

    @Test
    @DisplayName("Partner hospital accepts a service it offers and rejects one it does not")
    void partnerHospitalAcceptance() {
        PartnerHospital h = new PartnerHospital("H1", "City Imaging Centre", java.util.Map.of("MRI scan", 450.0));
        ExternalServiceRequest ok = new ExternalServiceRequest("R1", h, "MRI scan", 450.0);
        ExternalServiceRequest bad = new ExternalServiceRequest("R2", h, "CT scan", 0.0);
        assertTrue(h.acceptRequest(ok));
        assertFalse(h.acceptRequest(bad));
        assertEquals(ExternalServiceRequest.Status.ACCEPTED, ok.getStatus());
        assertEquals(ExternalServiceRequest.Status.REJECTED, bad.getStatus());
    }
}
