package com.example.backend.platform.supportdesk.domain;

import com.example.backend.platform.identity.domain.User;
import java.util.List;

public record SupportDeskAgentMembers(AgentAccess access, List<User> agents) {

    public SupportDeskAgentMembers {
        agents = List.copyOf(agents);
    }
}
