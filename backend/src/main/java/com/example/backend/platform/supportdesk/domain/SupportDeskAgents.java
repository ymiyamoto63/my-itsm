package com.example.backend.platform.supportdesk.domain;

import com.example.backend.platform.identity.domain.UserId;
import java.util.Set;

public record SupportDeskAgents(AgentAccess access, Set<UserId> agents) {

    public SupportDeskAgents {
        agents = Set.copyOf(agents);
    }
}
