package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.ApiToken;
import com.example.backend.platform.identity.domain.ApiTokenId;
import com.example.backend.platform.identity.domain.ApiTokenScope;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.UserId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ApiTokens {

    List<ApiToken> findByUser(UserId user);

    ApiToken insert(
            UserId user, String name, ApiTokenScope scope, Instant createdAt, Instant expiresAt, SecretToken secret);

    Optional<String> delete(UserId user, ApiTokenId id);

    void deleteAll(UserId user);

    void deleteExpired(UserId user, Instant now);

    Optional<ApiTokenUse> use(SecretToken presented, Instant now);
}
