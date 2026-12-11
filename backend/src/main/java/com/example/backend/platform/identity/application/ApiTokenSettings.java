package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.ApiToken;
import com.example.backend.platform.identity.domain.ApiTokenId;
import com.example.backend.platform.identity.domain.ApiTokenScope;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.Text;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class ApiTokenSettings {

    public static final int MAX_TOKENS = 10;
    static final int NAME_LIMIT = 100;

    private static final Logger LOG = LoggerFactory.getLogger(ApiTokenSettings.class);

    private final ApiTokens tokens;
    private final Clock clock;

    public ApiTokenSettings(ApiTokens tokens, Clock clock) {
        this.tokens = tokens;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ApiToken> list(User owner) {
        return tokens.findByUser(owner.id());
    }

    @Transactional
    public IssuedApiToken issue(User owner, String name, int lifetimeDays) {
        String label = Text.required(name, "name", NAME_LIMIT);
        Instant now = clock.instant();
        Instant expiresAt = ApiToken.expiryAfter(now, lifetimeDays);
        tokens.deleteExpired(owner.id(), now);
        if (tokens.findByUser(owner.id()).size() >= MAX_TOKENS) {
            throw new InvalidInputException("a user has at most " + MAX_TOKENS + " API tokens");
        }
        SecretToken secret = ApiToken.newSecret();
        ApiToken issued = tokens.insert(owner.id(), label, ApiTokenScope.EVERY_API, now, expiresAt, secret);
        LOG.info(
                "API_TOKEN_ISSUED {} to {} until {}",
                issued.id().value(),
                owner.id().value(),
                expiresAt);
        return new IssuedApiToken(issued, secret);
    }

    @Transactional
    public void revoke(User owner, ApiTokenId id) {
        if (!tokens.delete(owner.id(), id)) {
            throw new NotFoundException("no API token " + id.value());
        }
        LOG.info("API_TOKEN_REVOKED {} of {}", id.value(), owner.id().value());
    }
}
