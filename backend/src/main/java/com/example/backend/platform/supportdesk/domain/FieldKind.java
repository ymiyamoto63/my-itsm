package com.example.backend.platform.supportdesk.domain;

public enum FieldKind {
    SHORT_TEXT,
    LONG_TEXT,
    SELECT,
    MULTI_SELECT,
    DATE,
    NUMBER,
    CHECKBOX,
    USER;

    public boolean hasOptions() {
        return this == SELECT || this == MULTI_SELECT;
    }
}
