package com.example.backend.request.domain;

import com.example.backend.project.domain.FieldDefinition;
import com.example.backend.project.domain.FieldId;
import com.example.backend.project.domain.FormField;
import com.example.backend.project.domain.RequestType;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public record RequestContent(String summary, String details, List<Answer> answers) {

    private static final int SHORT_TEXT_LIMIT = 255;
    private static final int LONG_TEXT_LIMIT = 10_000;

    public RequestContent {
        summary = Text.required(summary, "summary", SHORT_TEXT_LIMIT);
        details = Text.optional(details, "details", LONG_TEXT_LIMIT);
        answers = List.copyOf(answers);
    }

    public static RequestContent fill(RequestType type, String summary, String details, Map<FieldId, String> values) {
        Set<FieldId> known = type.fields().stream().map(FormField::id).collect(Collectors.toSet());
        if (!known.containsAll(values.keySet())) {
            throw new InvalidInputException("an answer refers to a field that is not on this form");
        }
        List<Answer> answers = new ArrayList<>();
        for (FormField field : type.visibleFields(values)) {
            String value = valueFor(field.definition(), values.getOrDefault(field.id(), ""));
            if (!value.isEmpty()) {
                answers.add(new Answer(field.id(), field.definition().label(), value));
            }
        }
        return new RequestContent(summary, details, answers);
    }

    private static String valueFor(FieldDefinition field, String raw) {
        String value = switch (field.kind()) {
            case SHORT_TEXT -> Text.optional(raw, field.label(), SHORT_TEXT_LIMIT);
            case LONG_TEXT -> Text.optional(raw, field.label(), LONG_TEXT_LIMIT);
            case SELECT -> raw.strip();
        };
        if (value.isEmpty() && field.required()) {
            throw new InvalidInputException(field.label() + " is required");
        }
        if (!value.isEmpty() && !field.options().isEmpty() && !field.options().contains(value)) {
            throw new InvalidInputException(field.label() + " must be one of the options");
        }
        return value;
    }
}
