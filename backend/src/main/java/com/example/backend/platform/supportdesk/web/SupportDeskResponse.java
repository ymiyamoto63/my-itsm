package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.supportdesk.domain.PortalColor;
import com.example.backend.platform.supportdesk.domain.SupportDesk;
import java.util.UUID;

record SupportDeskResponse(UUID id, String key, String name, String description, Portal portal) {

    record Portal(String greeting, PortalColor color) {}

    static SupportDeskResponse of(SupportDesk supportDesk) {
        return new SupportDeskResponse(
                supportDesk.id().value(),
                supportDesk.key().value(),
                supportDesk.details().name(),
                supportDesk.details().description(),
                new Portal(supportDesk.portal().greeting(), supportDesk.portal().color()));
    }
}
