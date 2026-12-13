package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.AuthorizationCode;
import com.example.backend.platform.identity.domain.AuthorizationRequest;
import com.example.backend.platform.identity.domain.CodeChallenge;
import com.example.backend.platform.identity.domain.CredentialChange;
import com.example.backend.platform.identity.domain.CredentialChanged;
import com.example.backend.platform.identity.domain.OAuthClient;
import com.example.backend.platform.identity.domain.OAuthClientId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.SettingChange;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class AppAuthorizations {

    private final OAuthClients clients;
    private final AuthorizationCodes codes;
    private final ApiTokens tokens;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public AppAuthorizations(
            OAuthClients clients,
            AuthorizationCodes codes,
            ApiTokens tokens,
            Clock clock,
            ApplicationEventPublisher events) {
        this.clients = clients;
        this.codes = codes;
        this.tokens = tokens;
        this.clock = clock;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public OAuthClient check(AuthorizationParameters parameters) {
        return requestOf(parameters).client();
    }

    @Transactional
    public URI approve(User user, AuthorizationParameters parameters) {
        AuthorizationRequest request = requestOf(parameters);
        tokens.deleteExpired(user.id(), clock.instant());
        if (tokens.findByUser(user.id()).size() >= ApiTokenSettings.MAX_TOKENS) {
            throw new InvalidInputException("a user has at most " + ApiTokenSettings.MAX_TOKENS + " API tokens");
        }
        SecretToken code = SecretToken.generate();
        codes.insert(
                code,
                AuthorizationCode.issue(
                        request.client().id(), user.id(), request.redirectUri(), request.challenge(), clock.instant()));
        events.publishEvent(new CredentialChanged(
                user,
                CredentialChange.APP_AUTHORIZED,
                List.of(new SettingChange("app", "", request.client().name()))));
        return request.approvedWith(code);
    }

    @Transactional(readOnly = true)
    public URI deny(AuthorizationParameters parameters) {
        return requestOf(parameters).denied();
    }

    private AuthorizationRequest requestOf(AuthorizationParameters parameters) {
        OAuthClient client = clients.find(new OAuthClientId(parameters.clientId()))
                .orElseThrow(() -> new InvalidInputException("unknown client_id"));
        URI redirectUri = uriOf(parameters.redirectUri());
        if (!client.redirectsTo(redirectUri)) {
            throw new InvalidInputException("redirect_uri is not registered for the client");
        }
        if (!AuthorizationRequest.RESPONSE_TYPE.equals(parameters.responseType())) {
            throw new InvalidInputException("response_type must be " + AuthorizationRequest.RESPONSE_TYPE);
        }
        return new AuthorizationRequest(
                client,
                redirectUri,
                CodeChallenge.of(parameters.codeChallenge(), parameters.codeChallengeMethod()),
                parameters.state());
    }

    private static URI uriOf(String value) {
        try {
            return new URI(value);
        } catch (URISyntaxException e) {
            throw new InvalidInputException("redirect_uri is not a URI");
        }
    }
}
