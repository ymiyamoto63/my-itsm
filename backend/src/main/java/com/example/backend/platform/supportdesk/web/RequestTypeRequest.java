package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.supportdesk.domain.FieldDefinition;
import com.example.backend.platform.supportdesk.domain.FieldDraft;
import com.example.backend.platform.supportdesk.domain.FieldId;
import com.example.backend.platform.supportdesk.domain.FieldKind;
import com.example.backend.platform.supportdesk.domain.RequestTypeDraft;
import com.example.backend.platform.supportdesk.domain.ShownWhen;
import com.example.backend.platform.supportdesk.domain.WorkCategory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record RequestTypeRequest(
        @NotNull String name,
        @NotNull String description,
        @Nullable String group,
        @NotNull WorkCategory workCategory,
        @Nullable Boolean standardChange,
        @NotNull List<@NotNull @Valid Field> fields) {

    record Field(
            @Nullable UUID id,
            @NotNull String label,
            @NotNull FieldKind kind,
            boolean required,
            @NotNull List<@NotNull String> options,
            @Nullable @Valid Condition shownWhen) {}

    record Condition(@NotNull Integer field, @NotNull String option) {

        ShownWhen toShownWhen() {
            return new ShownWhen(field, option);
        }
    }

    RequestTypeDraft toDraft() {
        return new RequestTypeDraft(
                name,
                description,
                group == null ? "" : group,
                workCategory,
                Boolean.TRUE.equals(standardChange),
                fields.stream()
                        .map(field -> new FieldDraft(
                                field.id() == null ? null : new FieldId(field.id()),
                                new FieldDefinition(
                                        field.label(),
                                        field.kind(),
                                        field.required(),
                                        field.options(),
                                        field.shownWhen() == null
                                                ? null
                                                : field.shownWhen().toShownWhen())))
                        .toList());
    }
}
