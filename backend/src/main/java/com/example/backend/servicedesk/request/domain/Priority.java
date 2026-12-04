package com.example.backend.servicedesk.request.domain;

public enum Priority {
    HIGHEST("最高"),
    HIGH("高"),
    MEDIUM("中"),
    LOW("低"),
    LOWEST("最低");

    private final String label;

    Priority(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
