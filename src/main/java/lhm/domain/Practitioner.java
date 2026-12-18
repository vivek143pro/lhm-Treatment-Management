package lhm.domain;

import lhm.notification.Notifiable;
import lhm.notification.NotificationChannel;
import lhm.util.Require;

/** Abstract parent of ContactPractitioner and Specialist: shared data and behaviour. */
public abstract class Practitioner implements Notifiable {
    private final String practitionerId;
    private final String name;
    private final String email;
    private final NotificationChannel preferredChannel;

    protected Practitioner(String practitionerId, String name, String email, NotificationChannel preferredChannel) {
        this.practitionerId = Require.text(practitionerId, "practitionerId");
        this.name = Require.text(name, "name");
        this.email = Require.text(email, "email");
        this.preferredChannel = Require.notNull(preferredChannel, "preferredChannel");
    }

    @Override
    public String getContactAddress() { return email; }

    @Override
    public NotificationChannel getPreferredChannel() { return preferredChannel; }

    public abstract String getRoleTitle();

    public String getPractitionerId() { return practitionerId; }
    public String getName() { return name; }
    public String getEmail() { return email; }
}
