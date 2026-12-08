package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.domain.AuthorizationRequest;
import com.example.backend.platform.identity.domain.CodeChallenge;
import com.example.backend.platform.identity.domain.OAuthClient;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.URI;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OAuthDiscoveryController {

    static final String RESOURCE_METADATA = "/.well-known/oauth-protected-resource";
    static final String SERVER_METADATA = "/.well-known/oauth-authorization-server";
    static final String AUTHORIZATION_PAGE = "oauth/authorize";
    static final String TOKEN = "/api/oauth/token";
    static final String REGISTRATION = "/api/oauth/clients";

    record ResourceMetadata(
            String resource,
            @JsonProperty("authorization_servers") List<String> authorizationServers,
            @JsonProperty("bearer_methods_supported") List<String> bearerMethodsSupported) {}

    record ServerMetadata(
            String issuer,
            @JsonProperty("authorization_endpoint") String authorizationEndpoint,
            @JsonProperty("token_endpoint") String tokenEndpoint,
            @JsonProperty("registration_endpoint") String registrationEndpoint,
            @JsonProperty("response_types_supported") List<String> responseTypesSupported,
            @JsonProperty("grant_types_supported") List<String> grantTypesSupported,

            @JsonProperty("code_challenge_methods_supported")
            List<String> codeChallengeMethodsSupported,

            @JsonProperty("token_endpoint_auth_methods_supported")
            List<String> tokenEndpointAuthMethodsSupported) {}

    private final URI root;

    OAuthDiscoveryController(@Value("${app.base-url}") URI baseUrl) {
        this.root = baseUrl.resolve("/");
    }

    @GetMapping({RESOURCE_METADATA, RESOURCE_METADATA + ApiTokenAuthentication.TOOLS})
    ResourceMetadata resource() {
        return new ResourceMetadata(
                root.resolve(ApiTokenAuthentication.TOOLS.substring(1)).toString(),
                List.of(issuer()),
                List.of("header"));
    }

    @GetMapping(SERVER_METADATA)
    ServerMetadata server() {
        return new ServerMetadata(
                issuer(),
                root.resolve(AUTHORIZATION_PAGE).toString(),
                root.resolve(TOKEN.substring(1)).toString(),
                root.resolve(REGISTRATION.substring(1)).toString(),
                List.of(AuthorizationRequest.RESPONSE_TYPE),
                List.of(OAuthTokenController.GRANT_TYPE),
                List.of(CodeChallenge.METHOD),
                Stream.concat(Stream.of(OAuthClient.PUBLIC), OAuthClient.CONFIDENTIAL.stream())
                        .toList());
    }

    private String issuer() {
        String origin = root.toString();
        return origin.substring(0, origin.length() - 1);
    }
}
