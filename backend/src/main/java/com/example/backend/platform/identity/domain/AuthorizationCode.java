package com.example.backend.platform.identity.domain;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;

public record AuthorizationCode(
        OAuthClientId client, UserId user, URI redirectUri, CodeChallenge challenge, Instant expiresAt) {

    public static final Duration LIFETIME = Duration.ofMinutes(5);

    public static AuthorizationCode issue(
            OAuthClientId client, UserId user, URI redirectUri, CodeChallenge challenge, Instant now) {
        return new AuthorizationCode(client, user, redirectUri, challenge, now.plus(LIFETIME));
    }

    public boolean isRedeemableBy(OAuthClientId presenter, URI presentedRedirect, String verifier, Instant now) {
        return client.equals(presenter)
                && redirectUri.equals(presentedRedirect)
                && now.isBefore(expiresAt)
                && challenge.isMetBy(verifier);
    }
}
