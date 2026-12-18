package lhm.notification;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import lhm.util.Require;

/**
 * Bridge: Abstraction. Decides WHAT is said (subclasses implement composeMessage())
 * and hands the text to a NotificationChannel (the "bridge") for delivery.
 */
public abstract class Notification {
    private static final AtomicInteger SEQUENCE = new AtomicInteger(1);

    private final String notificationId;
    private final Notifiable recipient;
    private NotificationChannel channel;
    private LocalDateTime sentAt;
    private boolean delivered;

    protected Notification(Notifiable recipient) {
        this.recipient = Require.notNull(recipient, "recipient");
        this.notificationId = String.format("N-%04d", SEQUENCE.getAndIncrement());
    }

    /** Builds the text with composeMessage() and delegates delivery to the channel. */
    public void send() {
        if (channel == null) {
            throw new IllegalStateException("No channel set for " + notificationId);
        }
        this.delivered = channel.deliver(recipient.getContactAddress(channel), composeMessage());
        this.sentAt = LocalDateTime.now();
    }

    /** Can be called again at run time, e.g. to retry on SMS after an e-mail failure (R3, R6). */
    public void setChannel(NotificationChannel channel) {
        this.channel = Require.notNull(channel, "channel");
    }

    protected abstract String composeMessage();

    public String getNotificationId() { return notificationId; }
    public Notifiable getRecipient() { return recipient; }
    public NotificationChannel getChannel() { return channel; }
    public LocalDateTime getSentAt() { return sentAt; }
    public boolean isDelivered() { return delivered; }
}
