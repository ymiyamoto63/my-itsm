package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.AppAuthorizations;
import com.example.backend.platform.identity.application.AuthorizationParameters;
import com.example.backend.platform.identity.application.SignedInUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/oauth/authorizations")
class OAuthAuthorizationController {

    record ClientResponse(String name, String redirectsTo) {}

    record DecisionBody(@NotNull Boolean approved) {}

    record DecisionResponse(URI redirectUri) {}

    private final AppAuthorizations authorizations;

    OAuthAuthorizationController(AppAuthorizations authorizations) {
        this.authorizations = authorizations;
    }

    @GetMapping
    ClientResponse check(
            @RequestParam("client_id") String clientId,
            @RequestParam("redirect_uri") String redirectUri,
            @RequestParam("response_type") String responseType,
            @RequestParam("code_challenge") String codeChallenge,
            @RequestParam("code_challenge_method") String codeChallengeMethod,
            @RequestParam(required = false) @Nullable String state) {
        String name = authorizations
                .check(new AuthorizationParameters(
                        clientId, redirectUri, responseType, codeChallenge, codeChallengeMethod, state))
                .name();
        return new ClientResponse(name, destinationOf(URI.create(redirectUri)));
    }

    private static String destinationOf(URI redirectUri) {
        String host = redirectUri.getHost();
        return host == null ? redirectUri.getScheme() + ":" : host;
    }

    @PostMapping
    DecisionResponse decide(
            @AuthenticationPrincipal SignedInUser signedIn,
            @RequestParam("client_id") String clientId,
            @RequestParam("redirect_uri") String redirectUri,
            @RequestParam("response_type") String responseType,
            @RequestParam("code_challenge") String codeChallenge,
            @RequestParam("code_challenge_method") String codeChallengeMethod,
            @RequestParam(required = false) @Nullable String state,
            @Valid @RequestBody DecisionBody body) {
        var parameters = new AuthorizationParameters(
                clientId, redirectUri, responseType, codeChallenge, codeChallengeMethod, state);
        return new DecisionResponse(
                body.approved()
                        ? authorizations.approve(signedIn.user(), parameters)
                        : authorizations.deny(parameters));
    }
}
