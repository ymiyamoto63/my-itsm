package com.example.backend.alerting.alert.domain;

import org.jspecify.annotations.Nullable;

public record IntakeOutcome(Kind kind, @Nullable AlertId alert) {

    public enum Kind {
        CREATED,
        DEDUPLICATED,
        CLOSED,
        IGNORED
    }
}
