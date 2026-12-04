package com.example.backend.platform.identity.domain;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record ApiToken(
        ApiTokenId id,
        String name,
        Instant createdAt,
        @Nullable Instant lastUsedAt) {

    public static final String PREFIX = "mitsm_";

    public static SecretToken newSecret() {
        return new SecretToken(PREFIX + SecretToken.generate().value());
    }
}
