package lhm.notification;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lhm.util.Require;

/** Bridge: ConcreteImplementor. Simulated mobile push delivery (address = device token). */
public class PushChannel implements NotificationChannel {
    private final String appId;
    private final List<String> sent = new ArrayList<>();

    public PushChannel(String appId) {
        this.appId = Require.text(appId, "appId");
    }

    @Override
    public boolean deliver(String address, String message) {
        if (address == null || address.isBlank()) {
            return false;
        }
        sent.add(address + " | " + message);
        return true;
    }

    public String getAppId() { return appId; }
    public List<String> getSentMessages() { return Collections.unmodifiableList(sent); }
}
