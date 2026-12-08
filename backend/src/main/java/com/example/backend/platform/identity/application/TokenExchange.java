package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.AccountStatus;
import com.example.backend.platform.identity.domain.ApiToken;
import com.example.backend.platform.identity.domain.AuthorizationCode;
import com.example.backend.platform.identity.domain.OAuthClient;
import com.example.backend.platform.identity.domain.OAuthClientId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.shared.application.Anyone;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Anyone
public class TokenExchange {

    private final AuthorizationCodes codes;
    private final OAuthClients clients;
    private final ApiTokens tokens;
    private final Users users;
    private final Clock clock;

    public TokenExchange(AuthorizationCodes codes, OAuthClients clients, ApiTokens tokens, Users users, Clock clock) {
        this.codes = codes;
        this.clients = clients;
        this.tokens = tokens;
        this.users = users;
        this.clock = clock;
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
        boolean active = users.findAccountById(granted.user())
                .filter(account -> account.status() == AccountStatus.ACTIVE)
                .isPresent();
        if (client.isEmpty()
                || !client.get().isAuthenticatedBy(clientSecret)
                || !active
                || tokens.findByUser(granted.user()).size() >= ApiTokenSettings.MAX_TOKENS) {
            return Optional.empty();
        }
        SecretToken secret = ApiToken.newSecret();
        var _ = tokens.insert(granted.user(), client.get().name(), secret);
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
