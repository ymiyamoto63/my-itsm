package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.project.application.AgentScope;
import com.example.backend.shared.application.SignedIn;
import org.springframework.stereotype.Service;

@Service
@SignedIn
public class RequestUpdates {

    private final RequestWatchers watchers;
    private final Organizations organizations;
    private final AgentScope scope;

    RequestUpdates(RequestWatchers watchers, Organizations organizations, AgentScope scope) {
        this.watchers = watchers;
        this.organizations = organizations;
        this.scope = scope;
    }

    public void watch(User viewer, RequestChangeListener listener) {
        watchers.add(
                viewer,
                organizations.findByMember(viewer.id()).stream()
                        .map(Organization::id)
                        .toList(),
                scope.closedTo(viewer),
                listener);
    }
}
