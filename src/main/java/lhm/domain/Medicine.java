package lhm.domain;

import lhm.util.Require;

/**
 * Medicine or tablets: cost = unit price x quantity.
 * OCL-10 (invariant): context Medicine inv: self.unitPrice >= 0 and self.quantity >= 1
 */
public class Medicine extends TreatmentItem {
    private final double unitPrice;
    private final int quantity;

    public Medicine(String itemId, String name, double unitPrice, int quantity) {
        super(itemId, name);
        this.unitPrice = Require.nonNegative(unitPrice, "unitPrice");
        this.quantity = Require.positive(quantity, "quantity");
    }

    @Override
    public double calculateCost() {
        return unitPrice * quantity;
    }
}
