package com.example.backend.platform.itservice.domain;

public record ItService(ItServiceId id, ItServiceKey key, ItServiceDetails details, PortalLook portal) {

    public ItService withDetails(ItServiceDetails changed) {
        return new ItService(id, key, changed, portal);
    }

    public ItService withPortal(PortalLook changed) {
        return new ItService(id, key, details, changed);
    }
}
