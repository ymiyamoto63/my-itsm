package com.example.backend.platform.identity.domain;

import java.time.Duration;

public enum SetupPurpose {
    INVITATION,
    SIGN_UP,
    PASSWORD_RESET;

    public Duration validity() {
        return switch (this) {
            case INVITATION -> Duration.ofDays(7);
            case SIGN_UP -> Duration.ofDays(1);
            case PASSWORD_RESET -> Duration.ofHours(2);
        };
    }
}
