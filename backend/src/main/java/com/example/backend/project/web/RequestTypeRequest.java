package com.example.backend.project.web;

import com.example.backend.project.domain.FieldDefinition;
import com.example.backend.project.domain.FieldDraft;
import com.example.backend.project.domain.FieldId;
import com.example.backend.project.domain.FieldKind;
import com.example.backend.project.domain.RequestTypeDraft;
import com.example.backend.project.domain.WorkCategory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record RequestTypeRequest(
        @NotNull String name,
        @NotNull String description,
        @NotNull WorkCategory workCategory,
        @NotNull List<@NotNull @Valid Field> fields) {

    record Field(
            @Nullable UUID id,
            @NotNull String label,
            @NotNull FieldKind kind,
            boolean required,
            @NotNull List<@NotNull String> options) {}

    RequestTypeDraft toDraft() {
        return new RequestTypeDraft(
                name,
                description,
                workCategory,
                fields.stream()
                        .map(field -> new FieldDraft(
                                field.id() == null ? null : new FieldId(field.id()),
                                new FieldDefinition(field.label(), field.kind(), field.required(), field.options())))
                        .toList());
    }
}
