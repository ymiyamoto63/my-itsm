package com.example.backend.platform.identity.domain;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

public record AuthorizationRequest(
        OAuthClient client,
        URI redirectUri,
        CodeChallenge challenge,
        @Nullable String state) {

    public static final String RESPONSE_TYPE = "code";

    public URI approvedWith(SecretToken code) {
        return redirectWith(Map.of("code", code.value()));
    }

    public URI denied() {
        return redirectWith(Map.of("error", "access_denied"));
    }

    private URI redirectWith(Map<String, String> answer) {
        Map<String, String> parameters = new LinkedHashMap<>(answer);
        if (state != null) {
            parameters.put("state", state);
        }
        String query = parameters.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        String base = redirectUri.toString();
        return URI.create(base + (redirectUri.getRawQuery() == null ? "?" : "&") + query);
    }
}
