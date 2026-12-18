package lhm.domain;

import lhm.util.Ocl;
import lhm.util.Require;

/**
 * Cost breakdown for a course. Amounts can only change through the methods below (encapsulation),
 * so the total always equals base + surcharge + partner charges + restart fee.
 *
 * OCL-10 (invariant): self.baseCost >= 0 and self.insuranceSurcharge >= 0
 *                     and self.partnerCharges >= 0 and self.restartFee >= 0
 * enforced by Require.nonNegative() in the constructor and in addSurcharge().
 */
public class CostEstimate {
    private final String estimateId;
    private final double baseCost;
    private double insuranceSurcharge;
    private final double partnerCharges;
    private final double restartFee;
    private double coveredAmount;
    private boolean agreed;

    public CostEstimate(String estimateId, double baseCost, double partnerCharges, double restartFee) {
        this.estimateId = Require.text(estimateId, "estimateId");
        this.baseCost = Require.nonNegative(baseCost, "baseCost");
        this.partnerCharges = Require.nonNegative(partnerCharges, "partnerCharges");
        this.restartFee = Require.nonNegative(restartFee, "restartFee");
    }

    public double getTotal() {
        return baseCost + insuranceSurcharge + partnerCharges + restartFee;
    }

    /** BR3: insurers may add surcharges. */
    public void addSurcharge(double amount) {
        insuranceSurcharge += Require.nonNegative(amount, "amount");
    }

    /**
     * OCL-11 (invariant kept by a pre-condition):
     * context CostEstimate::applyCover(amount : Real)
     * pre: amount >= 0 and amount <= self.getTotal()
     * so that: self.coveredAmount >= 0 and self.coveredAmount <= self.getTotal()
     */
    public void applyCover(double amount) {
        Require.nonNegative(amount, "amount");
        Ocl.pre("OCL-11", amount <= getTotal() + 0.005, "cover cannot exceed the estimate total");
        this.coveredAmount = amount;
    }

    /** BR1: only the client's agreement marks the estimate as agreed. */
    public void agree() {
        this.agreed = true;
    }

    public double getClientPayable() { return getTotal() - coveredAmount; }
    public String getEstimateId() { return estimateId; }
    public double getBaseCost() { return baseCost; }
    public double getInsuranceSurcharge() { return insuranceSurcharge; }
    public double getPartnerCharges() { return partnerCharges; }
    public double getRestartFee() { return restartFee; }
    public double getCoveredAmount() { return coveredAmount; }
    public boolean isAgreed() { return agreed; }
}
