package com.example.backend.platform.identity.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public record OAuthClient(OAuthClientId id, String name, List<URI> redirectUris) {

    public static final String UNNAMED = "名前のないアプリ";
    static final int NAME_LIMIT = 100;
    static final int MAX_REDIRECT_URIS = 5;
    static final int URI_LIMIT = 2000;
    private static final Set<String> LOOPBACK_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]");

    public OAuthClient {
        redirectUris = List.copyOf(redirectUris);
    }

    public static String nameOf(@Nullable String requested) {
        String name = requested == null ? "" : Text.optional(requested, "client_name", NAME_LIMIT);
        return name.isEmpty() ? UNNAMED : name;
    }

    public static List<URI> redirectUrisOf(List<String> requested) {
        if (requested.isEmpty() || requested.size() > MAX_REDIRECT_URIS) {
            throw new InvalidInputException("redirect_uris must have 1 to " + MAX_REDIRECT_URIS + " URIs");
        }
        return requested.stream().map(OAuthClient::redirectUriOf).toList();
    }

    public boolean redirectsTo(URI uri) {
        return redirectUris.contains(uri);
    }

    private static URI redirectUriOf(String requested) {
        if (requested.length() > URI_LIMIT) {
            throw new InvalidInputException("a redirect URI must be at most " + URI_LIMIT + " characters");
        }
        try {
            URI uri = new URI(requested);
            if (!isAllowed(uri)) {
                throw new InvalidInputException("redirect URI not allowed: " + requested);
            }
            return uri;
        } catch (URISyntaxException e) {
            throw new InvalidInputException("redirect URI is not a URI: " + requested);
        }
    }

    private static boolean isAllowed(URI uri) {
        String scheme = uri.getScheme();
        if (scheme == null || uri.getRawFragment() != null) {
            return false;
        }
        return switch (scheme) {
            case "https" -> uri.getHost() != null;
            case "http" -> uri.getHost() != null && LOOPBACK_HOSTS.contains(uri.getHost());
            default -> scheme.contains(".");
        };
    }
}
