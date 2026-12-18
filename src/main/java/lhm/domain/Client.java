package lhm.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import lhm.notification.Notifiable;
import lhm.notification.NotificationChannel;
import lhm.notification.SmsChannel;
import lhm.util.Require;

/** A registered client (patient). Receives notifications, holds policies and owns a MedicalRecord. */
public class Client implements Notifiable {
    private final String clientId;
    private final String fullName;
    private final String email;
    private final String phone;
    private final NotificationChannel preferredChannel;
    private final List<InsurancePolicy> policies = new ArrayList<>();
    private final List<TreatmentCourse> courses = new ArrayList<>();
    private MedicalRecord medicalRecord;

    public Client(String clientId, String fullName, String email, String phone, NotificationChannel preferredChannel) {
        this.clientId = Require.text(clientId, "clientId");
        this.fullName = Require.text(fullName, "fullName");
        this.email = Require.text(email, "email");
        this.phone = Require.text(phone, "phone");
        this.preferredChannel = Require.notNull(preferredChannel, "preferredChannel");
    }

    public void addPolicy(InsurancePolicy policy) {
        policies.add(Require.notNull(policy, "policy"));
    }

    public Optional<InsurancePolicy> findPolicy(String policyNumber) {
        return policies.stream().filter(p -> p.getPolicyNumber().equals(policyNumber)).findFirst();
    }

    void addCourse(TreatmentCourse course) {
        courses.add(course);
    }

    /** The address for the client's preferred channel. */
    @Override
    public String getContactAddress() {
        return getContactAddress(preferredChannel);
    }

    /** SMS goes to the phone number, every other channel to the e-mail address. */
    @Override
    public String getContactAddress(NotificationChannel channel) {
        return channel instanceof SmsChannel ? phone : email;
    }

    @Override
    public NotificationChannel getPreferredChannel() { return preferredChannel; }

    public void setMedicalRecord(MedicalRecord medicalRecord) {
        this.medicalRecord = Require.notNull(medicalRecord, "medicalRecord");
    }

    public MedicalRecord getMedicalRecord() { return medicalRecord; }
    public String getClientId() { return clientId; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public List<InsurancePolicy> getPolicies() { return Collections.unmodifiableList(policies); }
    public List<TreatmentCourse> getCourses() { return Collections.unmodifiableList(courses); }
}
