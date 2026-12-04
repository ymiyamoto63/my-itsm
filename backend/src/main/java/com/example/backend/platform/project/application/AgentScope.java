package com.example.backend.platform.project.application;

import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.shared.application.MailGatewayOnly;
import com.example.backend.shared.application.SignedIn;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class AgentScope {

    private final ProjectAgentLists lists;

    public AgentScope(ProjectAgentLists lists) {
        this.lists = lists;
    }

    @Transactional(readOnly = true)
    public Set<ProjectKey> closedTo(User viewer) {
        return viewer.role() == Role.AGENT ? lists.closedTo(viewer.id()) : Set.of();
    }

    @Transactional(readOnly = true)
    public boolean handles(User viewer, ProjectKey project) {
        return !closedTo(viewer).contains(project);
    }

    @MailGatewayOnly
    @Transactional(readOnly = true)
    public boolean handlesMailFrom(User sender, ProjectKey project) {
        return handles(sender, project);
    }
}
