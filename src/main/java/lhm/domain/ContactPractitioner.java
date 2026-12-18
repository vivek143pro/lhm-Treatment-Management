package lhm.domain;

import lhm.notification.NotificationChannel;
import lhm.util.Require;

/** The practitioner who owns a course, estimates its cost and presents the estimate to the client. */
public class ContactPractitioner extends Practitioner {
    private final String department;

    public ContactPractitioner(String practitionerId, String name, String email,
                               NotificationChannel preferredChannel, String department) {
        super(practitionerId, name, email, preferredChannel);
        this.department = Require.text(department, "department");
    }

    /** Message 7 in the sequence diagram: show the estimate to the client. */
    public void presentEstimate(CostEstimate estimate) {
        Require.notNull(estimate, "estimate");
        System.out.printf("%s (%s) presents estimate %s: total AED %.2f, insurer covers AED %.2f, client pays AED %.2f%n",
                getName(), department, estimate.getEstimateId(), estimate.getTotal(),
                estimate.getCoveredAmount(), estimate.getClientPayable());
    }

    @Override
    public String getRoleTitle() { return "Contact Practitioner"; }

    public String getDepartment() { return department; }
}
