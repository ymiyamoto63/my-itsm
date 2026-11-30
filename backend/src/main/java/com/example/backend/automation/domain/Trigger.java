package com.example.backend.automation.domain;

import com.example.backend.identity.domain.Participant;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import java.util.Optional;

public enum Trigger {
    REQUEST_CREATED(false),
    STATUS_CHANGED(false),
    CUSTOMER_REPLIED(false),
    REQUEST_IDLE(true),
    SLA_NEARLY_BREACHED(true);

    private final boolean timed;

    Trigger(boolean timed) {
        this.timed = timed;
    }

    public boolean isTimed() {
        return timed;
    }

    public static Optional<Trigger> of(Activity activity, Participant reporter) {
        if (activity.actor().person().isEmpty()) {
            return Optional.empty();
        }
        return switch (activity.change()) {
            case ActivityChange.StatusChanged ignored -> Optional.of(STATUS_CHANGED);
            case ActivityChange.Commented comment
            when !comment.internal() && activity.actor().is(reporter) -> Optional.of(CUSTOMER_REPLIED);
            default -> Optional.empty();
        };
    }
}
