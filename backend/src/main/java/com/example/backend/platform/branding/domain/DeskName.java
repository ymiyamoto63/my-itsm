package com.example.backend.platform.branding.domain;

import java.util.Optional;

public record DeskName(String value) {

    public static final int LIMIT = 100;

    public DeskName {
        if (value.isBlank() || !value.strip().equals(value) || value.length() > LIMIT) {
            throw new IllegalArgumentException("a service desk name is 1 to 100 characters without surrounding spaces");
        }
    }

    public static Optional<DeskName> parse(String text) {
        String name = text.strip();
        return name.isEmpty() || name.length() > LIMIT ? Optional.empty() : Optional.of(new DeskName(name));
    }
}
