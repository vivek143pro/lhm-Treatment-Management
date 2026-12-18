package lhm.domain;

import lhm.util.Require;

/** An insurance company. Confirms (or rejects) cover for an estimate. */
public class Insurer {
    private final String insurerId;
    private final String name;

    public Insurer(String insurerId, String name) {
        this.insurerId = Require.text(insurerId, "insurerId");
        this.name = Require.text(name, "name");
    }

    /** Cover is confirmed when the policy was issued by this insurer and gives some cover. Otherwise exception E4. */
    public boolean confirmCover(InsurancePolicy policy, CostEstimate estimate) {
        Require.notNull(policy, "policy");
        Require.notNull(estimate, "estimate");
        return policy.getInsurer().getInsurerId().equals(insurerId) && policy.getCoveragePercent() > 0;
    }

    public String getInsurerId() { return insurerId; }
    public String getName() { return name; }
}
