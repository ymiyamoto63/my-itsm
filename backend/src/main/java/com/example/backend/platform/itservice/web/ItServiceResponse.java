package com.example.backend.platform.itservice.web;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.PortalColor;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record ItServiceResponse(
        UUID id,
        String key,
        String name,
        String description,
        @Nullable UUID departmentId,
        Portal portal) {

    record Portal(String greeting, PortalColor color) {}

    static ItServiceResponse of(ItService itService, User viewer) {
        return new ItServiceResponse(
                itService.id().value(),
                itService.key().value(),
                itService.details().name(),
                itService.details().description(),
                viewer.role().isStaff() ? itService.details().department().value() : null,
                new Portal(itService.portal().greeting(), itService.portal().color()));
    }
}
