package com.example.backend.project.domain;

import com.example.backend.identity.domain.User;
import java.util.List;

public record ProjectAgentMembers(AgentAccess access, List<User> agents) {

    public ProjectAgentMembers {
        agents = List.copyOf(agents);
    }
}
