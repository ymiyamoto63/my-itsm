package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.supportdesk.domain.FieldId;
import com.example.backend.platform.supportdesk.domain.FieldKind;

public record Answer(FieldId fieldId, String label, FieldKind kind, String value) {}
