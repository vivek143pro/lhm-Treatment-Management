package lhm;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import lhm.domain.MedicalRecord;
import lhm.exception.EntityNotFoundException;
import lhm.exception.RecordsUnavailableException;
import lhm.gateway.InMemoryRecordsGateway;

/** Tests of the Records System boundary (RecordsGateway) and of MedicalRecord. */
@DisplayName("Records System boundary")
class RecordsGatewayTest {
    private InMemoryRecordsGateway gateway;

    @BeforeEach
    void setUp() {
        gateway = new InMemoryRecordsGateway();
        gateway.addRecord("CL1", new MedicalRecord("MR-1", List.of("Penicillin", "Latex"), "History"));
    }

    @Test
    @DisplayName("A stored record is returned")
    void fetchKnownRecord() {
        assertEquals("MR-1", gateway.fetchMedicalRecord("CL1").getRecordId());
    }

    @Test
    @DisplayName("An unknown client has no record")
    void fetchUnknownRecord() {
        assertThrows(EntityNotFoundException.class, () -> gateway.fetchMedicalRecord("CL9"));
    }

    @Test
    @DisplayName("When the Records System is down, fetch and save throw RecordsUnavailableException (E3)")
    void unavailable() {
        gateway.setAvailable(false);
        assertThrows(RecordsUnavailableException.class, () -> gateway.fetchMedicalRecord("CL1"));
        assertThrows(RecordsUnavailableException.class, () -> gateway.saveFinalRecord(new TestFixture().draftCourse()));
    }

    @Test
    @DisplayName("Service comes back: fetch works again after the outage")
    void recovers() {
        gateway.setAvailable(false);
        gateway.setAvailable(true);
        assertNotNull(gateway.fetchMedicalRecord("CL1"));
    }

    @Test
    @DisplayName("hasAllergyTo() finds an allergen inside an item name")
    void allergyMatching() {
        MedicalRecord r = gateway.fetchMedicalRecord("CL1");
        assertTrue(r.hasAllergyTo(new lhm.domain.Medicine("M", "Penicillin V 250mg", 1, 1)));
        assertTrue(r.hasAllergyTo(new lhm.domain.Medicine("M", "latex gloves", 1, 1)));
        assertFalse(r.hasAllergyTo(new lhm.domain.Medicine("M", "Aspirin", 1, 1)));
    }

    @Test
    @DisplayName("An unverified record has no allergies and is flagged unverified")
    void unverifiedRecord() {
        MedicalRecord r = MedicalRecord.unverified("CL1");
        assertFalse(r.isVerified());
        assertTrue(r.getAllergies().isEmpty());
    }

    @Test
    @DisplayName("The allergy list cannot be changed from outside the record (encapsulation)")
    void allergyListIsReadOnly() {
        MedicalRecord r = gateway.fetchMedicalRecord("CL1");
        assertThrows(UnsupportedOperationException.class, () -> r.getAllergies().add("Dust"));
    }
}
