package com.example.backend.project.domain;

import com.example.backend.identity.domain.UserId;
import java.util.Set;

public record ProjectAgents(AgentAccess access, Set<UserId> agents) {

    public ProjectAgents {
        agents = Set.copyOf(agents);
    }
}
