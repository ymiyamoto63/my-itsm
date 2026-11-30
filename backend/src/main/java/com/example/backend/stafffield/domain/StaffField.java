package com.example.backend.stafffield.domain;

import com.example.backend.project.domain.FieldKind;
import com.example.backend.project.domain.FieldValue;
import java.util.List;

public record StaffField(StaffFieldId id, String label, FieldKind kind, List<String> options) {

    public StaffField {
        options = List.copyOf(options);
    }

    public String accept(String value) {
        return FieldValue.accept(kind, label, options, value);
    }
}
