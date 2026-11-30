package com.example.backend.project.domain;

public enum FieldKind {
    SHORT_TEXT,
    LONG_TEXT,
    SELECT,
    MULTI_SELECT,
    DATE,
    NUMBER,
    CHECKBOX;

    public boolean hasOptions() {
        return this == SELECT || this == MULTI_SELECT;
    }
}
