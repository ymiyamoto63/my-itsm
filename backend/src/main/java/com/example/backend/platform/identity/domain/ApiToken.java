package com.example.backend.platform.identity.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record ApiToken(
        ApiTokenId id,
        String name,
        ApiTokenScope scope,
        Instant createdAt,
        Instant expiresAt,
        @Nullable Instant lastUsedAt) {

    public static final String PREFIX = "mitsm_";
    public static final int DEFAULT_LIFETIME_DAYS = 90;
    public static final int MAX_LIFETIME_DAYS = 365;

    public static SecretToken newSecret() {
        return new SecretToken(PREFIX + SecretToken.generate().value());
    }

    public static Instant expiryAfter(Instant now, int days) {
        if (days < 1 || days > MAX_LIFETIME_DAYS) {
            throw new InvalidInputException("an API token lasts 1 to " + MAX_LIFETIME_DAYS + " days");
        }
        return now.plus(Duration.ofDays(days));
    }
}
