package lhm.notification;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lhm.util.Require;

/** Bridge: ConcreteImplementor. Simulated e-mail delivery; messages are kept so tests can inspect them. */
public class EmailChannel implements NotificationChannel {
    private final String smtpHost;
    private final List<String> sent = new ArrayList<>();

    public EmailChannel(String smtpHost) {
        this.smtpHost = Require.text(smtpHost, "smtpHost");
    }

    @Override
    public boolean deliver(String address, String message) {
        if (address == null || !address.contains("@")) {
            return false;
        }
        sent.add(address + " | " + message);
        return true;
    }

    public String getSmtpHost() { return smtpHost; }
    public List<String> getSentMessages() { return Collections.unmodifiableList(sent); }
}
