package com.example.backend.platform.supportdesk.domain;

public record SupportDesk(SupportDeskId id, SupportDeskKey key, SupportDeskDetails details, PortalLook portal) {

    public SupportDesk withDetails(SupportDeskDetails changed) {
        return new SupportDesk(id, key, changed, portal);
    }

    public SupportDesk withPortal(PortalLook changed) {
        return new SupportDesk(id, key, details, changed);
    }
}
