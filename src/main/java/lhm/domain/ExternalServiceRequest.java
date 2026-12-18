package lhm.domain;

import lhm.util.Require;

/** A request to a partner hospital for a service; carries the provider's charge (BR4). */
public class ExternalServiceRequest {

    public enum Status { PENDING, ACCEPTED, REJECTED }

    private final String requestId;
    private final PartnerHospital hospital;
    private final String serviceName;
    private final double providerCharge;
    private Status status = Status.PENDING;

    public ExternalServiceRequest(String requestId, PartnerHospital hospital, String serviceName, double providerCharge) {
        this.requestId = Require.text(requestId, "requestId");
        this.hospital = Require.notNull(hospital, "hospital");
        this.serviceName = Require.text(serviceName, "serviceName");
        this.providerCharge = Require.nonNegative(providerCharge, "providerCharge");
    }

    void markAccepted() { this.status = Status.ACCEPTED; }
    void markRejected() { this.status = Status.REJECTED; }

    public double getProviderCharge() { return providerCharge; }
    public boolean isAccepted() { return status == Status.ACCEPTED; }
    public Status getStatus() { return status; }
    public String getRequestId() { return requestId; }
    public PartnerHospital getHospital() { return hospital; }
    public String getServiceName() { return serviceName; }
}
