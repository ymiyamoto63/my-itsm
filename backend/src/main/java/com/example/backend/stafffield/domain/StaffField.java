package com.example.backend.stafffield.domain;

import com.example.backend.project.domain.FieldKind;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.List;

public record StaffField(StaffFieldId id, String label, FieldKind kind, List<String> options) {

    public static final int SHORT_TEXT_LIMIT = 255;
    public static final int LONG_TEXT_LIMIT = 10_000;

    public StaffField {
        options = List.copyOf(options);
    }

    public String accept(String value) {
        return switch (kind) {
            case SHORT_TEXT -> Text.optional(value, label, SHORT_TEXT_LIMIT);
            case LONG_TEXT -> Text.optional(value, label, LONG_TEXT_LIMIT);
            case SELECT -> chosen(value.strip());
        };
    }

    private String chosen(String value) {
        if (!value.isEmpty() && !options.contains(value)) {
            throw new InvalidInputException(label + " must be one of its options");
        }
        return value;
    }
}
