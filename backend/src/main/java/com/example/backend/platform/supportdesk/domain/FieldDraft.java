package com.example.backend.platform.supportdesk.domain;

import org.jspecify.annotations.Nullable;

public record FieldDraft(@Nullable FieldId id, FieldDefinition definition) {}
