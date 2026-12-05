package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.supportdesk.domain.FieldDefinition;
import com.example.backend.platform.supportdesk.domain.FieldId;
import com.example.backend.platform.supportdesk.domain.FieldValue;
import com.example.backend.platform.supportdesk.domain.FormField;
import com.example.backend.platform.supportdesk.domain.RequestType;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public record RequestContent(String summary, String details, List<Answer> answers) {

    public RequestContent {
        summary = Text.required(summary, "summary", FieldValue.SHORT_TEXT_LIMIT);
        details = Text.optional(details, "details", FieldValue.LONG_TEXT_LIMIT);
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
                answers.add(new Answer(
                        field.id(),
                        field.definition().label(),
                        field.definition().kind(),
                        value));
            }
        }
        return new RequestContent(summary, details, answers);
    }

    private static String valueFor(FieldDefinition field, String raw) {
        String value = FieldValue.accept(field.kind(), field.label(), field.options(), raw);
        if (value.isEmpty() && field.required()) {
            throw new InvalidInputException(field.label() + " is required");
        }
        return value;
    }
}
