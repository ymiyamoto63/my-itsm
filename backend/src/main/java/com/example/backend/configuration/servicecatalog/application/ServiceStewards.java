package com.example.backend.configuration.servicecatalog.application;

import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.SupportDeskHandlers;
import com.example.backend.shared.domain.ForbiddenException;
import org.springframework.stereotype.Component;

@Component
class ServiceStewards {

    private final SupportDeskHandlers handlers;

    ServiceStewards(SupportDeskHandlers handlers) {
        this.handlers = handlers;
    }

    void check(User actor, ItService service) {
        if (actor.role() == Role.ADMIN) {
            return;
        }
        if (!handlers.leadsDepartmentOf(actor.id(), service.key())) {
            throw new ForbiddenException("only admins and leads of the owning department manage this service");
        }
    }
}
