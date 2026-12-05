package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.supportdesk.domain.FieldKind;
import com.example.backend.platform.supportdesk.domain.RequestType;
import com.example.backend.platform.supportdesk.domain.ShownWhen;
import com.example.backend.platform.supportdesk.domain.WorkCategory;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record RequestTypeResponse(
        UUID id,
        String name,
        String description,
        String group,
        WorkCategory workCategory,
        boolean standardChange,
        List<Field> fields) {

    record Field(
            UUID id,
            String label,
            FieldKind kind,
            boolean required,
            List<String> options,
            @Nullable Condition shownWhen) {}

    record Condition(int field, String option) {}

    static RequestTypeResponse of(RequestType type) {
        return new RequestTypeResponse(
                type.id().value(),
                type.name(),
                type.description(),
                type.group(),
                type.workCategory(),
                type.standardChange(),
                type.fields().stream()
                        .map(field -> new Field(
                                field.id().value(),
                                field.definition().label(),
                                field.definition().kind(),
                                field.definition().required(),
                                field.definition().options(),
                                condition(field.definition().shownWhen())))
                        .toList());
    }

    private static @Nullable Condition condition(@Nullable ShownWhen shownWhen) {
        return shownWhen == null ? null : new Condition(shownWhen.field(), shownWhen.option());
    }
}
