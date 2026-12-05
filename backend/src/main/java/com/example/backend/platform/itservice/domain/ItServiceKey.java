package com.example.backend.platform.itservice.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.util.regex.Pattern;

public record ItServiceKey(String value) {

    private static final Pattern SHAPE = Pattern.compile("^[A-Z][A-Z0-9]{1,9}$");

    public ItServiceKey {
        if (!SHAPE.matcher(value).matches()) {
            throw new InvalidInputException(
                    "itService key must be 2 to 10 uppercase letters or digits, starting with a letter");
        }
    }
}
