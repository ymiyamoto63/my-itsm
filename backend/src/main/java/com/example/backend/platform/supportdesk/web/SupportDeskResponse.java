package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.domain.PortalColor;
import com.example.backend.platform.supportdesk.domain.SupportDesk;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record SupportDeskResponse(
        UUID id,
        String key,
        String name,
        String description,
        @Nullable UUID departmentId,
        Portal portal) {

    record Portal(String greeting, PortalColor color) {}

    static SupportDeskResponse of(SupportDesk supportDesk, User viewer) {
        return new SupportDeskResponse(
                supportDesk.id().value(),
                supportDesk.key().value(),
                supportDesk.details().name(),
                supportDesk.details().description(),
                viewer.role().isStaff() ? supportDesk.details().department().value() : null,
                new Portal(supportDesk.portal().greeting(), supportDesk.portal().color()));
    }
}
