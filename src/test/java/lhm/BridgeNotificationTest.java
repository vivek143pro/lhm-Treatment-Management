package lhm;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import lhm.domain.*;
import lhm.notification.*;

/** Tests of the Bridge pattern: notification types (abstraction) and delivery channels (implementors). */
@DisplayName("Bridge pattern: notifications and channels")
class BridgeNotificationTest {
    private TestFixture f;

    /** A channel written only for this test: shows a new implementor works with no change to any notification class. */
    private static class RecordingChannel implements NotificationChannel {
        final List<String> delivered = new ArrayList<>();

        @Override
        public boolean deliver(String address, String message) {
            delivered.add(address + " | " + message);
            return true;
        }
    }

    @BeforeEach
    void setUp() {
        f = new TestFixture();
    }

    @Test
    @DisplayName("EmailChannel delivers to a valid address and keeps the message")
    void emailDelivers() {
        assertTrue(f.email.deliver("a@b.com", "hello"));
        assertEquals("a@b.com | hello", f.email.getSentMessages().get(0));
    }

    @Test
    @DisplayName("EmailChannel fails for an invalid address")
    void emailRejectsInvalidAddress() {
        assertFalse(f.email.deliver("not-an-address", "hello"));
        assertFalse(f.email.deliver(null, "hello"));
        assertTrue(f.email.getSentMessages().isEmpty());
    }

    @Test
    @DisplayName("SmsChannel accepts a +971 number and rejects a malformed one")
    void smsValidation() {
        assertTrue(f.sms.deliver("+971501234567", "hello"));
        assertFalse(f.sms.deliver("12", "hello"));
        assertFalse(f.sms.deliver("abc", "hello"));
    }

    @Test
    @DisplayName("PushChannel fails for a blank device token")
    void pushValidation() {
        assertTrue(f.push.deliver("token-1", "hello"));
        assertFalse(f.push.deliver(" ", "hello"));
    }

    @Test
    @DisplayName("Each refined notification builds its own message text")
    void refinedMessages() {
        CourseActivatedNotification a = new CourseActivatedNotification(f.vivek, "C-001", java.time.LocalDate.of(2026, 12, 1));
        PlanChangedNotification p = new PlanChangedNotification(f.vivek, "C-001", java.time.LocalDate.of(2027, 1, 15), 3328.70);
        CourseCancelledNotification c = new CourseCancelledNotification(f.vivek, "C-001", "client request");
        a.setChannel(f.email); p.setChannel(f.email); c.setChannel(f.email);
        a.send(); p.send(); c.send();
        List<String> sent = f.email.getSentMessages();
        assertTrue(sent.get(0).contains("is now active") && sent.get(0).contains("2026-12-01"));
        assertTrue(sent.get(1).contains("has changed") && sent.get(1).contains("3328.70"));
        assertTrue(sent.get(2).contains("has been cancelled") && sent.get(2).contains("client request"));
    }

    @Test
    @DisplayName("send() without a channel throws IllegalStateException")
    void sendWithoutChannel() {
        Notification n = new CourseCancelledNotification(f.vivek, "C-001", "test");
        assertThrows(IllegalStateException.class, n::send);
    }

    @Test
    @DisplayName("The channel can be switched at run time with setChannel()")
    void switchChannelAtRunTime() {
        Notification n = new CourseCancelledNotification(f.aisha, "C-001", "test");
        n.setChannel(f.email);
        n.send();
        assertEquals(1, f.email.getSentMessages().size());
        n.setChannel(f.sms);
        n.send();
        assertEquals(1, f.sms.getSentMessages().size());
        assertTrue(f.sms.getSentMessages().get(0).startsWith("+971521234567"));
    }

    @Test
    @DisplayName("A failed delivery is recorded and the message can be retried on another channel (risks R3, R6)")
    void failedDeliveryThenRetry() {
        Client badEmail = new Client("CL3", "Test Client", "no-at-sign", "+971500000000", f.email);
        Notification n = new CourseCancelledNotification(badEmail, "C-001", "test");
        n.setChannel(f.email);
        n.send();
        assertFalse(n.isDelivered());
        n.setChannel(new RecordingChannel());
        n.send();
        assertTrue(n.isDelivered());
        assertNotNull(n.getSentAt());
    }

    @Test
    @DisplayName("A new channel works with the existing notifications without changing them (open/closed)")
    void newChannelNeedsNoChange() {
        RecordingChannel whatsapp = new RecordingChannel();
        Notification n = new CourseActivatedNotification(f.vivek, "C-001", java.time.LocalDate.of(2026, 12, 1));
        n.setChannel(whatsapp);
        n.send();
        assertEquals(1, whatsapp.delivered.size());
        assertTrue(whatsapp.delivered.get(0).contains("is now active"));
    }

    @Test
    @DisplayName("Client contact address depends on the preferred channel: phone for SMS, e-mail otherwise")
    void clientContactAddress() {
        assertEquals("vivek.gubbala@example.com", f.vivek.getContactAddress());
        assertEquals("+971521234567", f.aisha.getContactAddress());
        assertSame(f.sms, f.aisha.getPreferredChannel());
    }

    @Test
    @DisplayName("Client.getContactAddress(channel) gives the phone for SMS and the e-mail for any other channel")
    void clientAddressPerChannel() {
        assertEquals("+971521234567", f.aisha.getContactAddress(f.sms));
        assertEquals("aisha.adil@example.com", f.aisha.getContactAddress(f.email));
        assertEquals("aisha.adil@example.com", f.aisha.getContactAddress(f.push));
    }

    @Test
    @DisplayName("notifyParties() sends each recipient the message through the recipient's own channel")
    void notifyPartiesUsesPreferredChannels() {
        TreatmentCourse c = f.draftCourse();
        f.system.allocateSpecialist(c.getCourseId(), "P2");
        f.system.cancelCourse(c.getCourseId());
        assertEquals(2, f.email.getSentMessages().size());
        assertEquals(1, f.push.getSentMessages().size());
        assertEquals(0, f.sms.getSentMessages().size());
        assertTrue(f.push.getSentMessages().get(0).startsWith("nagaraju.gubbala@lhm.example"));
    }

    @Test
    @DisplayName("A client who prefers SMS receives the message on the phone number")
    void smsClientReceivesSms() {
        TreatmentCourse c = f.system.openCourse("CL2", "P1");
        f.system.cancelCourse(c.getCourseId());
        assertEquals(1, f.sms.getSentMessages().size());
        assertTrue(f.sms.getSentMessages().get(0).startsWith("+971521234567"));
    }

    @Test
    @DisplayName("notifyParties() has no message type for a COMPLETED course")
    void noNotificationForCompleted() {
        TreatmentCourse c = f.activeCourse();
        f.system.completeCourse(c.getCourseId(), 2500.0);
        assertThrows(lhm.exception.BusinessRuleException.class, () -> f.system.notifyParties(c.getCourseId(), "x"));
    }
}
