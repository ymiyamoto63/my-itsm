package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.TokenExchange;
import com.example.backend.platform.identity.domain.ApiToken;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Duration;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OAuthTokenController {

    static final String GRANT_TYPE = "authorization_code";

    record TokenError(String error) {}

    record IssuedToken(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("token_type") String tokenType,
            @JsonProperty("expires_in") long expiresIn) {}

    private final TokenExchange exchange;

    OAuthTokenController(TokenExchange exchange) {
        this.exchange = exchange;
    }

    @PostMapping(path = OAuthDiscoveryController.TOKEN, consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ResponseEntity<?> token(
            @RequestParam(name = "grant_type", required = false) @Nullable String grantType,
            @RequestParam(required = false) @Nullable String code,
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) @Nullable String authorization,
            @RequestParam(name = "client_id", required = false) @Nullable String clientId,
            @RequestParam(name = "client_secret", required = false) @Nullable String clientSecret,
            @RequestParam(name = "redirect_uri", required = false) @Nullable String redirectUri,
            @RequestParam(name = "code_verifier", required = false) @Nullable String codeVerifier) {
        if (!GRANT_TYPE.equals(grantType)) {
            return error("unsupported_grant_type");
        }
        Optional<ClientCredentials> basic = ClientCredentials.fromBasic(authorization);
        String presentedId = basic.map(ClientCredentials::id).orElse(clientId);
        String presentedSecret = basic.map(ClientCredentials::secret).orElse(clientSecret);
        if (code == null || presentedId == null || redirectUri == null || codeVerifier == null) {
            return error("invalid_request");
        }
        return exchange.redeem(code, presentedId, presentedSecret, redirectUri, codeVerifier)
                .<ResponseEntity<?>>map(secret -> ResponseEntity.ok()
                        .cacheControl(CacheControl.noStore())
                        .body(new IssuedToken(
                                secret.value(),
                                "Bearer",
                                Duration.ofDays(ApiToken.DEFAULT_LIFETIME_DAYS).toSeconds())))
                .orElseGet(() -> error("invalid_grant"));
    }

    private static ResponseEntity<?> error(String code) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .cacheControl(CacheControl.noStore())
                .body(new TokenError(code));
    }
}
