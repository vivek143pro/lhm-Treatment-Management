package lhm.notification;

/** Anything that can receive a notification (Client and Practitioner). */
public interface Notifiable {
    String getContactAddress();
    NotificationChannel getPreferredChannel();

    /**
     * The address to use when a message is delivered through the given channel. A notification that is switched to
     * another channel with setChannel() must use an address that suits that channel (a phone number for SMS, an
     * e-mail address for e-mail). By default the single contact address is used.
     */
    default String getContactAddress(NotificationChannel channel) {
        return getContactAddress();
    }
}
