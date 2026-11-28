package com.example.backend.shared.domain;

public final class Text {

    private Text() {}

    public static String required(String value, String name, int maxLength) {
        String stripped = value.strip();
        if (stripped.isEmpty()) {
            throw new InvalidInputException(name + " is required");
        }
        return limited(stripped, name, maxLength);
    }

    public static String optional(String value, String name, int maxLength) {
        return limited(value.strip(), name, maxLength);
    }

    private static String limited(String value, String name, int maxLength) {
        if (value.codePointCount(0, value.length()) > maxLength) {
            throw new InvalidInputException(name + " must be at most " + maxLength + " characters");
        }
        return value;
    }
}
