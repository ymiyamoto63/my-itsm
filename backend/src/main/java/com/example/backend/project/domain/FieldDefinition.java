package com.example.backend.project.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.HashSet;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record FieldDefinition(
        String label,
        FieldKind kind,
        boolean required,
        List<String> options,
        @Nullable ShownWhen shownWhen) {

    public FieldDefinition {
        label = Text.required(label, "field label", 100);
        options = options.stream()
                .map(option -> Text.required(option, "option", 100))
                .toList();
        if (kind == FieldKind.SELECT && options.isEmpty()) {
            throw new InvalidInputException("a select field needs at least one option");
        }
        if (kind != FieldKind.SELECT && !options.isEmpty()) {
            throw new InvalidInputException("only a select field has options");
        }
        if (new HashSet<>(options).size() != options.size()) {
            throw new InvalidInputException("options must be unique");
        }
    }
}
