package lhm.domain;

import lhm.util.Require;

/**
 * A client's policy with one insurer. Owns the surcharge (BR3) and cover calculations.
 *
 * OCL-11 (invariant): context InsurancePolicy
 *                     inv: self.coveragePercent >= 0 and self.coveragePercent <= 100 and self.surchargeRate >= 0
 */
public class InsurancePolicy {
    private final String policyNumber;
    private final Insurer insurer;
    private final double surchargeRate;
    private final double coveragePercent;

    /**
     * @param surchargeRate   fraction of the base cost added as surcharge (0.10 = 10 %)
     * @param coveragePercent share of the total paid by the insurer (0-100)
     */
    public InsurancePolicy(String policyNumber, Insurer insurer, double surchargeRate, double coveragePercent) {
        this.policyNumber = Require.text(policyNumber, "policyNumber");
        this.insurer = Require.notNull(insurer, "insurer");
        this.surchargeRate = Require.nonNegative(surchargeRate, "surchargeRate");
        if (coveragePercent < 0 || coveragePercent > 100) {
            throw new IllegalArgumentException("OCL-11 invariant violated: coveragePercent must be between 0 and 100");
        }
        this.coveragePercent = coveragePercent;
    }

    public double getSurcharge(CostEstimate estimate) {
        return estimate.getBaseCost() * surchargeRate;
    }

    public double calculateCover(CostEstimate estimate) {
        return estimate.getTotal() * coveragePercent / 100.0;
    }

    public String getPolicyNumber() { return policyNumber; }
    public Insurer getInsurer() { return insurer; }
    public double getSurchargeRate() { return surchargeRate; }
    public double getCoveragePercent() { return coveragePercent; }
}
