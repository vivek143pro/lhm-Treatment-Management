package lhm.domain;

import lhm.util.Require;

/** A consultation or check-up: cost = hours x hourly rate. */
public class Consultation extends TreatmentItem {
    private final double durationHours;
    private final double hourlyRate;

    public Consultation(String itemId, String name, double durationHours, double hourlyRate) {
        super(itemId, name);
        this.durationHours = Require.nonNegative(durationHours, "durationHours");
        this.hourlyRate = Require.nonNegative(hourlyRate, "hourlyRate");
    }

    @Override
    public double calculateCost() {
        return durationHours * hourlyRate;
    }
}
