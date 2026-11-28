package com.example.backend.request.domain;

public record WorkflowStatus(StatusId id, String name, StatusCategory category) {

    public StatusLabel label() {
        return new StatusLabel(name, category);
    }
}
