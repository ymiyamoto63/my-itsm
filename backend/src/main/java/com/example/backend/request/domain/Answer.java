package com.example.backend.request.domain;

import com.example.backend.project.domain.FieldId;
import com.example.backend.project.domain.FieldKind;

public record Answer(FieldId fieldId, String label, FieldKind kind, String value) {}
