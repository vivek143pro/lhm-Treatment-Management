package lhm.domain;

import lhm.util.Require;

/** A vaccination: cost = the dose cost. */
public class Vaccination extends TreatmentItem {
    private final String vaccineName;
    private final double doseCost;

    public Vaccination(String itemId, String name, String vaccineName, double doseCost) {
        super(itemId, name);
        this.vaccineName = Require.text(vaccineName, "vaccineName");
        this.doseCost = Require.nonNegative(doseCost, "doseCost");
    }

    public String getVaccineName() { return vaccineName; }

    @Override
    public double calculateCost() {
        return doseCost;
    }
}
