package com.example.backend.request.domain;

import com.example.backend.project.domain.FieldId;

public record Answer(FieldId fieldId, String label, String value) {}
