package com.example.backend.platform.project.domain;

import com.example.backend.platform.identity.domain.UserId;
import java.util.Set;

public record ProjectAgents(AgentAccess access, Set<UserId> agents) {

    public ProjectAgents {
        agents = Set.copyOf(agents);
    }
}
