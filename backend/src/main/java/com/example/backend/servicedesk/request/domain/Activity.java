package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.identity.domain.User;
import java.time.Instant;

public record Activity(ActivityId id, Actor actor, ActivityChange change, Instant at) {

    public boolean isVisibleTo(User viewer) {
        return viewer.role().isStaff() || change.visibleToCustomer();
    }
}
