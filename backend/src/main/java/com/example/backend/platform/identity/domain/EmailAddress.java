package com.example.backend.platform.identity.domain;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

public record EmailAddress(String value) {

    private static final Pattern SHAPE = Pattern.compile("^[^@\\s]+@[^@\\s]+$");

    public EmailAddress {
        if (!SHAPE.matcher(value).matches() || !value.equals(value.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("not a normalized email address: " + value);
        }
    }

    public String domain() {
        return value.substring(value.indexOf('@') + 1);
    }

    public static Optional<EmailAddress> parse(String raw) {
        String normalized = raw.strip().toLowerCase(Locale.ROOT);
        return SHAPE.matcher(normalized).matches() ? Optional.of(new EmailAddress(normalized)) : Optional.empty();
    }
}
