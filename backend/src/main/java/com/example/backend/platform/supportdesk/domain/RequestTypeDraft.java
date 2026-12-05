package com.example.backend.platform.supportdesk.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.List;
import java.util.Objects;

public record RequestTypeDraft(
        String name,
        String description,
        String group,
        WorkCategory workCategory,
        boolean standardChange,
        List<FieldDraft> fields) {

    public static final int MAX_FIELDS = 30;
    public static final int GROUP_LIMIT = 50;

    public RequestTypeDraft {
        name = Text.required(name, "name", 100);
        description = Text.optional(description, "description", 1000);
        group = Text.optional(group, "group", GROUP_LIMIT);
        fields = List.copyOf(fields);
        if (standardChange && workCategory != WorkCategory.CHANGE) {
            throw new InvalidInputException("only a change request type is a standard change");
        }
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
        if (fields.stream().anyMatch(field -> field.definition().kind() == FieldKind.USER)) {
            throw new InvalidInputException("only staff fields can hold a user");
        }
        for (int position = 0; position < fields.size(); position++) {
            checkCondition(fields, position);
        }
    }

    private static void checkCondition(List<FieldDraft> fields, int position) {
        ShownWhen condition = fields.get(position).definition().shownWhen();
        if (condition == null) {
            return;
        }
        if (condition.field() >= position) {
            throw new InvalidInputException("a condition refers to an earlier field");
        }
        FieldDefinition controlling = fields.get(condition.field()).definition();
        if (!controlling.options().contains(condition.option())) {
            throw new InvalidInputException("a condition uses an option of an earlier select field");
        }
    }
}
