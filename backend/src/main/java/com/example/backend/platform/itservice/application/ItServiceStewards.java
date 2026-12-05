package com.example.backend.platform.itservice.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.shared.domain.ForbiddenException;
import org.springframework.stereotype.Component;

@Component
public class ItServiceStewards {

    private final ItServiceHandlers handlers;

    ItServiceStewards(ItServiceHandlers handlers) {
        this.handlers = handlers;
    }

    public boolean manages(User actor, ItServiceKey itService) {
        return switch (actor.role()) {
            case ADMIN -> true;
            case AGENT -> handlers.leadsDepartmentOf(actor.id(), itService);
            case CUSTOMER -> false;
        };
    }

    public void check(User actor, ItServiceKey itService) {
        if (!manages(actor, itService)) {
            throw new ForbiddenException(
                    "only admins and leads of the owning department change the settings of " + itService.value());
        }
    }
}
