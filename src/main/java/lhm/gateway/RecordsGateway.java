package lhm.gateway;

import lhm.domain.MedicalRecord;
import lhm.domain.TreatmentCourse;

/** Boundary to the legacy system and global document system (dependency inversion). */
public interface RecordsGateway {

    /** @throws lhm.exception.RecordsUnavailableException if the Records System cannot be reached (E3) */
    MedicalRecord fetchMedicalRecord(String clientId);

    void saveFinalRecord(TreatmentCourse course);
}
