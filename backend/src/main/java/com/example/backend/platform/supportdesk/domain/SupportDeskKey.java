package com.example.backend.platform.supportdesk.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.util.regex.Pattern;

public record SupportDeskKey(String value) {

    private static final Pattern SHAPE = Pattern.compile("^[A-Z][A-Z0-9]{1,9}$");

    public SupportDeskKey {
        if (!SHAPE.matcher(value).matches()) {
            throw new InvalidInputException(
                    "supportDesk key must be 2 to 10 uppercase letters or digits, starting with a letter");
        }
    }
}
