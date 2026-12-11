package com.example.backend.integration.automation.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import java.util.List;

public enum Trigger {
    REQUEST_CREATED(false),
    STATUS_CHANGED(false),
    CUSTOMER_REPLIED(false),
    COMMENT_ADDED(false),
    PRIORITY_CHANGED(false),
    ASSIGNEE_CHANGED(false),
    REQUEST_IDLE(true),
    STATUS_UNCHANGED(true),
    SLA_NEARLY_BREACHED(true);

    private final boolean timed;

    Trigger(boolean timed) {
        this.timed = timed;
    }

    public boolean isTimed() {
        return timed;
    }

    public static List<Trigger> of(Activity activity, Participant reporter) {
        if (activity.actor().person().isEmpty()) {
            return List.of();
        }
        return switch (activity.change()) {
            case ActivityChange.StatusChanged ignored -> List.of(STATUS_CHANGED);
            case ActivityChange.PriorityChanged ignored -> List.of(PRIORITY_CHANGED);
            case ActivityChange.AssigneeChanged ignored -> List.of(ASSIGNEE_CHANGED);
            case ActivityChange.Commented comment
            when !comment.internal() && activity.actor().is(reporter) -> List.of(CUSTOMER_REPLIED, COMMENT_ADDED);
            case ActivityChange.Commented ignored -> List.of(COMMENT_ADDED);
            default -> List.of();
        };
    }
}
