package com.example.backend.platform.project.web;

import com.example.backend.platform.project.domain.AgentAccess;
import com.example.backend.platform.project.domain.ProjectAgentMembers;
import java.util.List;
import java.util.UUID;

record ProjectAgentsResponse(AgentAccess access, List<Agent> agents) {

    record Agent(UUID id, String displayName, String email) {}

    static ProjectAgentsResponse of(ProjectAgentMembers members) {
        return new ProjectAgentsResponse(
                members.access(),
                members.agents().stream()
                        .map(user -> new Agent(
                                user.id().value(),
                                user.displayName(),
                                user.email().value()))
                        .toList());
    }
}
