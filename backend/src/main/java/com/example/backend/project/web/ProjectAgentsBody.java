package com.example.backend.project.web;

import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.AgentAccess;
import com.example.backend.project.domain.ProjectAgents;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

record ProjectAgentsBody(
        @NotNull AgentAccess access, @NotNull List<UUID> agentIds) {

    ProjectAgents toAgents() {
        return new ProjectAgents(access, agentIds.stream().map(UserId::new).collect(Collectors.toSet()));
    }
}
