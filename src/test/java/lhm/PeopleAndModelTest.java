package lhm;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import lhm.domain.*;
import lhm.notification.Notification;
import lhm.notification.CourseCancelledNotification;

/** Tests of the people classes (inheritance, role titles) and of the remaining model getters and associations. */
@DisplayName("People and model classes")
class PeopleAndModelTest {
    private TestFixture f;

    @BeforeEach
    void setUp() {
        f = new TestFixture();
    }

    @Test
    @DisplayName("Inheritance and polymorphism: each Practitioner subclass has its own role title")
    void roleTitles() {
        List<Practitioner> staff = List.of(f.contact, f.surgeon);
        assertEquals("Contact Practitioner", staff.get(0).getRoleTitle());
        assertEquals("Specialist (Surgeon)", staff.get(1).getRoleTitle());
    }

    @Test
    @DisplayName("Practitioner data is inherited by both subclasses")
    void inheritedData() {
        assertEquals("P1", f.contact.getPractitionerId());
        assertEquals("Suresh Rao", f.contact.getName());
        assertEquals("suresh.rao@lhm.example", f.contact.getEmail());
        assertEquals("suresh.rao@lhm.example", f.contact.getContactAddress());
        assertEquals("Cardiology", f.contact.getDepartment());
        assertEquals("Surgeon", f.surgeon.getSpecialisation());
        assertSame(f.push, f.surgeon.getPreferredChannel());
    }

    @Test
    @DisplayName("presentEstimate() shows the total, the cover and what the client pays")
    void presentEstimateOutput() {
        TreatmentCourse c = f.draftCourse();
        f.system.estimateCost(c.getCourseId());
        CostEstimate e = f.system.applyInsurance(c.getCourseId(), "POL-1");
        PrintStream original = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        System.setOut(new PrintStream(captured));
        try {
            f.contact.presentEstimate(e);
        } finally {
            System.setOut(original);
        }
        String text = captured.toString();
        assertTrue(text.contains("Suresh Rao"));
        assertTrue(text.contains("2838.00"));
        assertTrue(text.contains("567.60"));
    }

    @Test
    @DisplayName("Client data, policies and courses are available and cannot be changed from outside")
    void clientData() {
        assertEquals("Vivek Gubbala", f.vivek.getFullName());
        assertEquals("vivek.gubbala@example.com", f.vivek.getEmail());
        assertEquals("+971501234567", f.vivek.getPhone());
        assertTrue(f.vivek.findPolicy("POL-1").isPresent());
        assertTrue(f.vivek.findPolicy("POL-2").isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> f.vivek.getPolicies().clear());
        TreatmentCourse c = f.system.openCourse("CL1", "P1");
        assertEquals(List.of(c), f.vivek.getCourses());
        assertThrows(UnsupportedOperationException.class, () -> f.vivek.getCourses().clear());
    }

    @Test
    @DisplayName("A course exposes its items, estimates and requests only as read-only lists")
    void courseListsAreReadOnly() {
        TreatmentCourse c = f.draftCourse();
        assertThrows(UnsupportedOperationException.class, () -> c.getItems().clear());
        assertThrows(UnsupportedOperationException.class, () -> c.getEstimateHistory().clear());
        assertThrows(UnsupportedOperationException.class, () -> c.getSpecialists().clear());
        assertThrows(UnsupportedOperationException.class, () -> c.getExternalRequests().clear());
    }

    @Test
    @DisplayName("A new course starts as DRAFT with a planned end date 30 days after the start")
    void newCourseDefaults() {
        TreatmentCourse c = f.system.openCourse("CL1", "P1");
        assertEquals(CourseStatus.DRAFT, c.getStatus());
        assertEquals(c.getStartDate().plusDays(TreatmentCourse.DEFAULT_DURATION_DAYS), c.getPlannedEndDate());
        assertNull(c.getLatestEstimate());
        assertSame(f.vivek, c.getClient());
    }

    @Test
    @DisplayName("Item, vaccination, insurer, hospital and request getters")
    void modelGetters() {
        Vaccination v = new Vaccination("V1", "Flu vaccination", "Flu 2026", 25.0);
        assertEquals("V1", v.getItemId());
        assertEquals("Flu vaccination", v.getName());
        assertEquals("Flu 2026", v.getVaccineName());
        assertEquals("SafeLife", f.insurer.getName());
        assertEquals("INS1", f.insurer.getInsurerId());
        assertEquals("City Imaging Centre", f.partner.getName());
        assertEquals("H1", f.partner.getHospitalId());
        assertEquals(450.0, f.partner.getChargeFor("MRI scan"), 0.001);
        assertThrows(IllegalArgumentException.class, () -> f.partner.getChargeFor("CT scan"));
        ExternalServiceRequest r = new ExternalServiceRequest("R1", f.partner, "MRI scan", 450.0);
        assertEquals(ExternalServiceRequest.Status.PENDING, r.getStatus());
        assertEquals("MRI scan", r.getServiceName());
        assertSame(f.partner, r.getHospital());
        assertEquals(0.10, f.policyVivek.getSurchargeRate(), 0.0001);
        assertSame(f.insurer, f.policyVivek.getInsurer());
    }

    @Test
    @DisplayName("Notification ids are unique and in the format N-0001")
    void notificationIds() {
        Notification a = new CourseCancelledNotification(f.vivek, "C-001", "x");
        Notification b = new CourseCancelledNotification(f.vivek, "C-001", "x");
        assertTrue(a.getNotificationId().matches("N-\\d{4}"));
        assertNotEquals(a.getNotificationId(), b.getNotificationId());
        assertSame(f.vivek, a.getRecipient());
        assertNull(a.getChannel());
    }
}
