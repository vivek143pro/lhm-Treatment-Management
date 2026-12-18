package lhm.gateway;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lhm.domain.MedicalRecord;
import lhm.domain.TreatmentCourse;
import lhm.exception.EntityNotFoundException;
import lhm.exception.RecordsUnavailableException;
import lhm.util.Require;

/** Test double for the Records System: seed data in a map, plus a switch to simulate an outage (E3, R1, R6). */
public class InMemoryRecordsGateway implements RecordsGateway {
    private final Map<String, MedicalRecord> records = new HashMap<>();
    private final List<TreatmentCourse> savedFinalRecords = new ArrayList<>();
    private boolean available = true;

    public void addRecord(String clientId, MedicalRecord record) {
        records.put(Require.text(clientId, "clientId"), Require.notNull(record, "record"));
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    @Override
    public MedicalRecord fetchMedicalRecord(String clientId) {
        if (!available) {
            throw new RecordsUnavailableException("Records System is unavailable");
        }
        MedicalRecord record = records.get(clientId);
        if (record == null) {
            throw new EntityNotFoundException("No medical record for client " + clientId);
        }
        return record;
    }

    @Override
    public void saveFinalRecord(TreatmentCourse course) {
        if (!available) {
            throw new RecordsUnavailableException("Records System is unavailable");
        }
        savedFinalRecords.add(Require.notNull(course, "course"));
    }

    public List<TreatmentCourse> getSavedFinalRecords() {
        return Collections.unmodifiableList(savedFinalRecords);
    }
}
