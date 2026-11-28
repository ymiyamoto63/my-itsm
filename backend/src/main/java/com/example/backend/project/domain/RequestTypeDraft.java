package com.example.backend.project.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.List;
import java.util.Objects;

public record RequestTypeDraft(String name, String description, WorkCategory workCategory, List<FieldDraft> fields) {

    public static final int MAX_FIELDS = 30;

    public RequestTypeDraft {
        name = Text.required(name, "name", 100);
        description = Text.optional(description, "description", 1000);
        fields = List.copyOf(fields);
        if (fields.size() > MAX_FIELDS) {
            throw new InvalidInputException("a request type has at most " + MAX_FIELDS + " fields");
        }
        long existingIds =
                fields.stream().map(FieldDraft::id).filter(Objects::nonNull).count();
        long distinctIds = fields.stream()
                .map(FieldDraft::id)
                .filter(Objects::nonNull)
                .distinct()
                .count();
        if (existingIds != distinctIds) {
            throw new InvalidInputException("a field appears twice");
        }
    }
}
