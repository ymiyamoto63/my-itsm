package com.example.backend.itsm.change.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.Duration;
import java.time.Instant;

public record ChangeFreeze(ChangeFreezeId id, String name, Instant start, Instant end) {

    public static final int MAX_NAME_LENGTH = 100;

    public static final Duration LONGEST = Duration.ofDays(92);

    public ChangeFreeze {
        name = name.strip();
        if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
            throw new InvalidInputException("a change freeze is named in 1 to " + MAX_NAME_LENGTH + " characters");
        }
        if (!end.isAfter(start)) {
            throw new InvalidInputException("a change freeze ends after it starts");
        }
        if (Duration.between(start, end).compareTo(LONGEST) > 0) {
            throw new InvalidInputException("a change freeze lasts at most 92 days");
        }
    }
}
