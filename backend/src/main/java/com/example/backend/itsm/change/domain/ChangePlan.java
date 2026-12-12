package com.example.backend.itsm.change.domain;

import com.example.backend.servicedesk.request.domain.ChangeRisk;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Duration;
import java.time.Instant;

public record ChangePlan(ChangeRisk risk, Instant start, Instant end) {

    public static final Duration LONGEST = Duration.ofDays(30);

    public ChangePlan {
        if (!end.isAfter(start)) {
            throw new InvalidInputException("a change ends after it starts");
        }
        if (Duration.between(start, end).compareTo(LONGEST) > 0) {
            throw new InvalidInputException("a change lasts at most 30 days");
        }
    }

    public boolean overlaps(ChangePlan other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }
}
