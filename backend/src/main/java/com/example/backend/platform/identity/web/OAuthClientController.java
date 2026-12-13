package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.AttemptLimits;
import com.example.backend.platform.identity.application.ClientRegistration;
import com.example.backend.platform.identity.application.IssuedClient;
import com.example.backend.platform.identity.domain.AttemptKind;
import com.example.backend.platform.identity.domain.AuthorizationRequest;
import com.example.backend.platform.identity.domain.OAuthClient;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.shared.domain.InvalidInputException;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OAuthClientController {

    record RegistrationBody(
            @JsonProperty("redirect_uris") @NotNull List<@NotNull String> redirectUris,
            @JsonProperty("client_name") @Nullable String clientName,

            @JsonProperty("token_endpoint_auth_method") @Nullable
            String tokenEndpointAuthMethod) {}

    record RegisteredClient(
            @JsonProperty("client_id") String clientId,
            @JsonProperty("client_secret") @Nullable String clientSecret,
            @JsonProperty("client_name") String clientName,
            @JsonProperty("redirect_uris") List<String> redirectUris,
            @JsonProperty("token_endpoint_auth_method") String tokenEndpointAuthMethod,
            @JsonProperty("grant_types") List<String> grantTypes,
            @JsonProperty("response_types") List<String> responseTypes) {

        static RegisteredClient of(IssuedClient registered, @Nullable String requestedMethod) {
            OAuthClient client = registered.client();
            SecretToken secret = registered.secret();
            return new RegisteredClient(
                    client.id().value(),
                    secret == null ? null : secret.value(),
                    client.name(),
                    client.redirectUris().stream().map(URI::toString).toList(),
                    secret == null || requestedMethod == null ? OAuthClient.PUBLIC : requestedMethod,
                    List.of(OAuthTokenController.GRANT_TYPE),
                    List.of(AuthorizationRequest.RESPONSE_TYPE));
        }
    }

    record RegistrationError(
            String error,
            @JsonProperty("error_description") @Nullable String errorDescription) {}

    private final ClientRegistration registration;
    private final AttemptLimits limits;

    OAuthClientController(ClientRegistration registration, AttemptLimits limits) {
        this.registration = registration;
        this.limits = limits;
    }

    @PostMapping(OAuthDiscoveryController.REGISTRATION)
    @ResponseStatus(HttpStatus.CREATED)
    RegisteredClient register(@Valid @RequestBody RegistrationBody body, HttpServletRequest request) {
        limits.admit(AttemptKind.OAUTH_CLIENT_REGISTRATION, request.getRemoteAddr(), request.getRemoteAddr());
        return RegisteredClient.of(
                registration.register(body.clientName(), body.redirectUris(), body.tokenEndpointAuthMethod()),
                body.tokenEndpointAuthMethod());
    }

    @ExceptionHandler({
        InvalidInputException.class,
        HttpMessageNotReadableException.class,
        MethodArgumentNotValidException.class
    })
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    RegistrationError rejected(Exception exception) {
        return new RegistrationError("invalid_client_metadata", exception.getMessage());
    }
}
