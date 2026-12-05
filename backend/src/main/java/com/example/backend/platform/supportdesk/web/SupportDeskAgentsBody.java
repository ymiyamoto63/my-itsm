package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.AgentAccess;
import com.example.backend.platform.supportdesk.domain.SupportDeskAgents;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

record SupportDeskAgentsBody(
        @NotNull AgentAccess access, @NotNull List<UUID> agentIds) {

    SupportDeskAgents toAgents() {
        return new SupportDeskAgents(access, agentIds.stream().map(UserId::new).collect(Collectors.toSet()));
    }
}
