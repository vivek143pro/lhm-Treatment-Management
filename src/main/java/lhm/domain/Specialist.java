package lhm.domain;

import lhm.notification.NotificationChannel;
import lhm.util.Require;

/** A surgeon or consultant allocated to a course. */
public class Specialist extends Practitioner {
    private final String specialisation;

    public Specialist(String practitionerId, String name, String email,
                      NotificationChannel preferredChannel, String specialisation) {
        super(practitionerId, name, email, preferredChannel);
        this.specialisation = Require.text(specialisation, "specialisation");
    }

    @Override
    public String getRoleTitle() { return "Specialist (" + specialisation + ")"; }

    public String getSpecialisation() { return specialisation; }
}
