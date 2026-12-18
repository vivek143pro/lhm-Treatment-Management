package lhm.domain;

import java.util.HashMap;
import java.util.Map;
import lhm.util.Require;

/** Another hospital that supplies services LHM cannot provide in-house, at its own prices. */
public class PartnerHospital {
    private final String hospitalId;
    private final String name;
    private final Map<String, Double> servicePrices;

    public PartnerHospital(String hospitalId, String name, Map<String, Double> servicePrices) {
        this.hospitalId = Require.text(hospitalId, "hospitalId");
        this.name = Require.text(name, "name");
        this.servicePrices = new HashMap<>(Require.notNull(servicePrices, "servicePrices"));
    }

    public boolean offers(String service) {
        return servicePrices.containsKey(service);
    }

    public double getChargeFor(String service) {
        Double price = servicePrices.get(service);
        if (price == null) {
            throw new IllegalArgumentException(name + " does not offer " + service);
        }
        return price;
    }

    /** Accepts the request if the hospital offers the service; updates the request's status. */
    public boolean acceptRequest(ExternalServiceRequest request) {
        Require.notNull(request, "request");
        if (offers(request.getServiceName())) {
            request.markAccepted();
            return true;
        }
        request.markRejected();
        return false;
    }

    public String getHospitalId() { return hospitalId; }
    public String getName() { return name; }
}
