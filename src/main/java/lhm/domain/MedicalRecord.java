package lhm.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lhm.util.Require;

/** A client's history and allergies. Owned by exactly one Client (composition 1..1). */
public class MedicalRecord {
    private final String recordId;
    private final List<String> allergies;
    private final String historySummary;
    private final boolean verified;

    public MedicalRecord(String recordId, List<String> allergies, String historySummary) {
        this(recordId, allergies, historySummary, true);
    }

    private MedicalRecord(String recordId, List<String> allergies, String historySummary, boolean verified) {
        this.recordId = Require.text(recordId, "recordId");
        this.allergies = new ArrayList<>(Require.notNull(allergies, "allergies"));
        this.historySummary = Require.notNull(historySummary, "historySummary");
        this.verified = verified;
    }

    /** Exception flow E3: placeholder used when the Records System is unavailable. */
    public static MedicalRecord unverified(String clientId) {
        return new MedicalRecord("UNVERIFIED-" + clientId, List.of(),
                "History unavailable - Records System could not be reached", false);
    }

    /** True if the item's name mentions any recorded allergen (case-insensitive). */
    public boolean hasAllergyTo(TreatmentItem item) {
        Require.notNull(item, "item");
        String name = item.getName().toLowerCase();
        for (String allergen : allergies) {
            if (name.contains(allergen.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    public String getRecordId() { return recordId; }
    public List<String> getAllergies() { return Collections.unmodifiableList(allergies); }
    public String getHistorySummary() { return historySummary; }
    public boolean isVerified() { return verified; }
}
