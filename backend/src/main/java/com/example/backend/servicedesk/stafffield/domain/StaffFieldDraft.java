package com.example.backend.servicedesk.stafffield.domain;

import com.example.backend.platform.supportdesk.domain.FieldDefinition;
import com.example.backend.platform.supportdesk.domain.FieldKind;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record StaffFieldDraft(@Nullable StaffFieldId id, String label, FieldKind kind, List<String> options) {

    public StaffFieldDraft {
        FieldDefinition definition = new FieldDefinition(label, kind, false, options, null);
        label = definition.label();
        options = definition.options();
    }
}
