package com.example.backend.request.application;

import com.example.backend.identity.domain.User;
import com.example.backend.organization.application.Organizations;
import com.example.backend.organization.domain.Organization;
import com.example.backend.shared.application.SignedIn;
import org.springframework.stereotype.Service;

@Service
@SignedIn
public class RequestUpdates {

    private final RequestWatchers watchers;
    private final Organizations organizations;

    RequestUpdates(RequestWatchers watchers, Organizations organizations) {
        this.watchers = watchers;
        this.organizations = organizations;
    }

    public void watch(User viewer, RequestChangeListener listener) {
        watchers.add(
                viewer,
                organizations.findByMember(viewer.id()).stream()
                        .map(Organization::id)
                        .toList(),
                listener);
    }
}
