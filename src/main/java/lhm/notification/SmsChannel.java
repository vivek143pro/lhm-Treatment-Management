package lhm.notification;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lhm.util.Require;

/** Bridge: ConcreteImplementor. Simulated SMS delivery. */
public class SmsChannel implements NotificationChannel {
    private final String senderId;
    private final List<String> sent = new ArrayList<>();

    public SmsChannel(String senderId) {
        this.senderId = Require.text(senderId, "senderId");
    }

    @Override
    public boolean deliver(String address, String message) {
        if (address == null || !address.matches("\\+?[0-9]{7,15}")) {
            return false;
        }
        sent.add(address + " | " + message);
        return true;
    }

    public String getSenderId() { return senderId; }
    public List<String> getSentMessages() { return Collections.unmodifiableList(sent); }
}
