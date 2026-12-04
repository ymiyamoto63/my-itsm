package com.example.backend.platform.identity.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.nio.charset.StandardCharsets;

public record NewPassword(String value) {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_BYTES = 72;

    public NewPassword {
        if (value.codePointCount(0, value.length()) < MIN_LENGTH) {
            throw new InvalidInputException("the password must be at least " + MIN_LENGTH + " characters");
        }
        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new InvalidInputException("the password must be at most " + MAX_BYTES + " bytes");
        }
    }

    @Override
    public String toString() {
        return "NewPassword[hidden]";
    }
}
