package lhm.domain;

import lhm.util.Require;

/** An operation: cost = theatre fee + surgeon fee. */
public class Operation extends TreatmentItem {
    private final double theatreFee;
    private final double surgeonFee;

    public Operation(String itemId, String name, double theatreFee, double surgeonFee) {
        super(itemId, name);
        this.theatreFee = Require.nonNegative(theatreFee, "theatreFee");
        this.surgeonFee = Require.nonNegative(surgeonFee, "surgeonFee");
    }

    @Override
    public double calculateCost() {
        return theatreFee + surgeonFee;
    }
}
