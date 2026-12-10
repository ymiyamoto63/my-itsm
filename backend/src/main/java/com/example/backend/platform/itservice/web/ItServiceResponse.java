package com.example.backend.platform.itservice.web;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.PortalColor;
import com.example.backend.platform.itservice.domain.PortalIcon;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record ItServiceResponse(
        UUID id,
        String key,
        String name,
        String description,
        @Nullable UUID departmentId,
        boolean repliesNeedApproval,
        boolean manageable,
        @Nullable String departmentPortalUrl,
        Portal portal) {

    record Portal(String greeting, PortalColor color, PortalIcon icon) {}

    static ItServiceResponse of(
            ItService itService, User viewer, boolean manageable, @Nullable String departmentPortalUrl) {
        return new ItServiceResponse(
                itService.id().value(),
                itService.key().value(),
                itService.details().name(),
                itService.details().description(),
                viewer.role().isStaff() ? itService.details().department().value() : null,
                viewer.role().isStaff() && itService.details().repliesNeedApproval(),
                manageable,
                departmentPortalUrl,
                new Portal(
                        itService.portal().greeting(),
                        itService.portal().color(),
                        itService.portal().icon()));
    }
}
