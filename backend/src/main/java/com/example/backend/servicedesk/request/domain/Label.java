package com.example.backend.servicedesk.request.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.text.Normalizer;
import java.util.regex.Pattern;

public record Label(String value) implements Comparable<Label> {

    public static final int MAX_LENGTH = 50;
    private static final Pattern SPACE = Pattern.compile("\\s");

    public Label {
        value = Normalizer.normalize(value, Normalizer.Form.NFKC).strip();
        if (value.isEmpty() || value.length() > MAX_LENGTH) {
            throw new InvalidInputException("a label must be 1 to " + MAX_LENGTH + " characters");
        }
        if (SPACE.matcher(value).find()) {
            throw new InvalidInputException("a label cannot contain spaces");
        }
    }

    @Override
    public int compareTo(Label other) {
        return value.compareTo(other.value);
    }
}
