package com.example.backend.platform.identity.domain;

import java.time.Duration;

public enum AttemptKind {
    SIGN_IN_FAILURE(5, 50, Duration.ofMinutes(15)),
    PASSWORD_RESET(3, 20, Duration.ofHours(1)),
    ASSISTANT_QUESTION(60, 600, Duration.ofHours(1)),
    MAIL_INTAKE(120, 3000, Duration.ofHours(1)),
    ALERT_INTAKE(1200, 6000, Duration.ofHours(1)),
    OAUTH_CLIENT_REGISTRATION(10, 10, Duration.ofHours(1));

    public static final Duration LONGEST_WINDOW = Duration.ofHours(1);

    private final int perAccount;
    private final int perClientAddress;
    private final Duration window;

    AttemptKind(int perAccount, int perClientAddress, Duration window) {
        this.perAccount = perAccount;
        this.perClientAddress = perClientAddress;
        this.window = window;
    }

    public Duration window() {
        return window;
    }

    public boolean allowsAnother(long byAccount, long byClientAddress) {
        return byAccount < perAccount && byClientAddress < perClientAddress;
    }
}
