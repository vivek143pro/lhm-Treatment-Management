package lhm.domain;

import lhm.util.Require;

/** Abstract billable part of a course. Each subclass supplies its own cost rule (polymorphism). */
public abstract class TreatmentItem {
    private final String itemId;
    private final String name;

    protected TreatmentItem(String itemId, String name) {
        this.itemId = Require.text(itemId, "itemId");
        this.name = Require.text(name, "name");
    }

    public abstract double calculateCost();

    public String getItemId() { return itemId; }
    public String getName() { return name; }
}
