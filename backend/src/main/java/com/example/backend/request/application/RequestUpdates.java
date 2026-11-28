package com.example.backend.request.application;

import com.example.backend.identity.domain.User;
import com.example.backend.shared.application.SignedIn;
import org.springframework.stereotype.Service;

@Service
@SignedIn
public class RequestUpdates {

    private final RequestWatchers watchers;

    RequestUpdates(RequestWatchers watchers) {
        this.watchers = watchers;
    }

    public void watch(User viewer, RequestChangeListener listener) {
        watchers.add(viewer, listener);
    }
}
