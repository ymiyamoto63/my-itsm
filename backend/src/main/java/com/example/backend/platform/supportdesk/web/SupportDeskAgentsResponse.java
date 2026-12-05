package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.supportdesk.domain.AgentAccess;
import com.example.backend.platform.supportdesk.domain.SupportDeskAgentMembers;
import java.util.List;
import java.util.UUID;

record SupportDeskAgentsResponse(AgentAccess access, List<Agent> agents) {

    record Agent(UUID id, String displayName, String email) {}

    static SupportDeskAgentsResponse of(SupportDeskAgentMembers members) {
        return new SupportDeskAgentsResponse(
                members.access(),
                members.agents().stream()
                        .map(user -> new Agent(
                                user.id().value(),
                                user.displayName(),
                                user.email().value()))
                        .toList());
    }
}
