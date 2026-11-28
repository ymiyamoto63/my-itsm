package com.example.backend.automation.domain;

import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Participant;
import java.util.Optional;

public enum Trigger {
    REQUEST_CREATED,
    STATUS_CHANGED,
    CUSTOMER_REPLIED;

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
