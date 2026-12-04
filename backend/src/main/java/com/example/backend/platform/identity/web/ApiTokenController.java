package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.ApiTokenSettings;
import com.example.backend.platform.identity.application.IssuedApiToken;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.ApiToken;
import com.example.backend.platform.identity.domain.ApiTokenId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/account/tokens")
class ApiTokenController {

    record NameBody(@NotNull String name) {}

    record TokenResponse(
            UUID id,
            String name,
            Instant createdAt,
            @Nullable Instant lastUsedAt) {

        static TokenResponse of(ApiToken token) {
            return new TokenResponse(token.id().value(), token.name(), token.createdAt(), token.lastUsedAt());
        }
    }

    record IssuedResponse(TokenResponse token, String secret) {

        static IssuedResponse of(IssuedApiToken issued) {
            return new IssuedResponse(
                    TokenResponse.of(issued.token()), issued.secret().value());
        }
    }

    private final ApiTokenSettings settings;

    ApiTokenController(ApiTokenSettings settings) {
        this.settings = settings;
    }

    @GetMapping
    List<TokenResponse> list(@AuthenticationPrincipal SignedInUser signedIn) {
        return settings.list(signedIn.user()).stream().map(TokenResponse::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    IssuedResponse issue(@AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody NameBody body) {
        return IssuedResponse.of(settings.issue(signedIn.user(), body.name()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revoke(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        settings.revoke(signedIn.user(), new ApiTokenId(id));
    }
}
