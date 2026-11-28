package com.example.backend.project.domain;

import org.jspecify.annotations.Nullable;

public record FieldDraft(@Nullable FieldId id, FieldDefinition definition) {}
