package lhm.notification;

/** Bridge: Implementor. Knows HOW a message is delivered, not what it says. */
public interface NotificationChannel {

    /** @return true if the message was delivered, false if delivery failed (risk R3). */
    boolean deliver(String address, String message);
}
