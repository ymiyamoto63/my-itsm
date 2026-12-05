package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.shared.application.MailGatewayOnly;
import com.example.backend.shared.application.SignedIn;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class AgentScope {

    private final SupportDeskHandlers handlers;

    public AgentScope(SupportDeskHandlers handlers) {
        this.handlers = handlers;
    }

    @Transactional(readOnly = true)
    public Set<SupportDeskKey> closedTo(User viewer) {
        return viewer.role() == Role.AGENT ? handlers.closedTo(viewer.id()) : Set.of();
    }

    @Transactional(readOnly = true)
    public boolean handles(User viewer, SupportDeskKey supportDesk) {
        return !closedTo(viewer).contains(supportDesk);
    }

    @MailGatewayOnly
    @Transactional(readOnly = true)
    public boolean handlesMailFrom(User sender, SupportDeskKey supportDesk) {
        return handles(sender, supportDesk);
    }
}
