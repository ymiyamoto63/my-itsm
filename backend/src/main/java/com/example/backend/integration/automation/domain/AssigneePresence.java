package com.example.backend.integration.automation.domain;

import com.example.backend.platform.identity.domain.Participant;
import org.jspecify.annotations.Nullable;

public enum AssigneePresence {
    ANY,
    ASSIGNED,
    UNASSIGNED;

    boolean matches(@Nullable Participant assignee) {
        return switch (this) {
            case ANY -> true;
            case ASSIGNED -> assignee != null;
            case UNASSIGNED -> assignee == null;
        };
    }
}
