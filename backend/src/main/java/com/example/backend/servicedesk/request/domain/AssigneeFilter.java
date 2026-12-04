package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.identity.domain.UserId;
import java.util.Set;

public record AssigneeFilter(boolean me, boolean unassigned, Set<UserId> users) {

    public AssigneeFilter {
        users = Set.copyOf(users);
    }

    public boolean isAnyone() {
        return !me && !unassigned && users.isEmpty();
    }
}
