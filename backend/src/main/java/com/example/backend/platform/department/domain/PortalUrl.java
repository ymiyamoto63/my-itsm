package com.example.backend.platform.department.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Set;

public record PortalUrl(String value) {

    public static final int LIMIT = 2000;
    private static final Set<String> SCHEMES = Set.of("http", "https");

    public PortalUrl {
        value = value.strip();
        if (value.length() > LIMIT) {
            throw new InvalidInputException("a portal URL must be at most " + LIMIT + " characters");
        }
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            throw new InvalidInputException("portal URL is not a URL: " + value);
        }
        if (uri.getScheme() == null
                || !SCHEMES.contains(uri.getScheme().toLowerCase(Locale.ROOT))
                || uri.getHost() == null
                || uri.getRawUserInfo() != null) {
            throw new InvalidInputException("a portal URL must be an http or https URL with a host: " + value);
        }
    }
}
