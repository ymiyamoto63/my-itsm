package com.example.backend.integration.notification.domain;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public record QueuedMail(UUID id, Mail mail, int attempts) {

    public static final int MAX_ATTEMPTS = 10;

    static final Duration FIRST_WAIT = Duration.ofMinutes(1);

    static final Duration LONGEST_WAIT = Duration.ofHours(1);

    public QueuedMail failedOnce() {
        return new QueuedMail(id, mail, attempts + 1);
    }

    public boolean hasRunOutOfAttempts() {
        return attempts >= MAX_ATTEMPTS;
    }

    public Duration waitBeforeRetry() {
        Duration doubled = FIRST_WAIT.multipliedBy(1L << (attempts - 1));
        return Collections.min(List.of(doubled, LONGEST_WAIT));
    }
}
