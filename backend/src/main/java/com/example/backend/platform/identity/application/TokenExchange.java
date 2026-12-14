package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.AccountStatus;
import com.example.backend.platform.identity.domain.ApiToken;
import com.example.backend.platform.identity.domain.ApiTokenScope;
import com.example.backend.platform.identity.domain.AuthorizationCode;
import com.example.backend.platform.identity.domain.CredentialChange;
import com.example.backend.platform.identity.domain.CredentialChanged;
import com.example.backend.platform.identity.domain.OAuthClient;
import com.example.backend.platform.identity.domain.OAuthClientId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.domain.SettingChange;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Anyone
public class TokenExchange {

    private static final Logger LOG = LoggerFactory.getLogger(TokenExchange.class);

    private final AuthorizationCodes codes;
    private final OAuthClients clients;
    private final ApiTokens tokens;
    private final Users users;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public TokenExchange(
            AuthorizationCodes codes,
            OAuthClients clients,
            ApiTokens tokens,
            Users users,
            Clock clock,
            ApplicationEventPublisher events) {
        this.codes = codes;
        this.clients = clients;
        this.tokens = tokens;
        this.users = users;
        this.clock = clock;
        this.events = events;
    }

    @Transactional
    public Optional<SecretToken> redeem(
            String code, String clientId, @Nullable String clientSecret, String redirectUri, String verifier) {
        OAuthClientId presenter = new OAuthClientId(clientId);
        Optional<URI> redirect = uriOf(redirectUri);
        Optional<AuthorizationCode> issued = codes.take(new SecretToken(code));
        if (issued.isEmpty()
                || redirect.isEmpty()
                || !issued.get().isRedeemableBy(presenter, redirect.get(), verifier, clock.instant())) {
            return Optional.empty();
        }
        AuthorizationCode granted = issued.get();
        Optional<OAuthClient> client = clients.find(presenter);
        Optional<UserAccount> account =
                users.findAccountById(granted.user()).filter(found -> found.status() == AccountStatus.ACTIVE);
        tokens.deleteExpired(granted.user(), clock.instant());
        if (client.isEmpty()
                || !client.get().isAuthenticatedBy(clientSecret)
                || account.isEmpty()
                || tokens.findByUser(granted.user()).size() >= ApiTokenSettings.MAX_TOKENS) {
            return Optional.empty();
        }
        SecretToken secret = ApiToken.newSecret();
        Instant now = clock.instant();
        Instant expiresAt = ApiToken.expiryAfter(now, ApiToken.DEFAULT_LIFETIME_DAYS);
        ApiToken token =
                tokens.insert(granted.user(), client.get().name(), ApiTokenScope.MCP_TOOLS, now, expiresAt, secret);
        LOG.info(
                "API_TOKEN_ISSUED {} to {} for app {} until {}",
                token.id().value(),
                granted.user().value(),
                presenter.value(),
                expiresAt);
        events.publishEvent(new CredentialChanged(
                account.get().user(),
                CredentialChange.API_TOKEN_ISSUED,
                List.of(new SettingChange("name", "", client.get().name()))));
        return Optional.of(secret);
    }

    private static Optional<URI> uriOf(String value) {
        try {
            return Optional.of(new URI(value));
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
    }
}
