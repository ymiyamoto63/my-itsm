package com.example.backend.platform.workflow.domain;

public record WorkflowStatus(StatusId id, String name, StatusCategory category) {

    public StatusLabel label() {
        return new StatusLabel(name, category);
    }
}
