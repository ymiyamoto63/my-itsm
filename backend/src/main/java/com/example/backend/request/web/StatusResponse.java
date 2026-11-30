package com.example.backend.request.web;

import com.example.backend.workflow.domain.StatusCategory;
import com.example.backend.workflow.domain.WorkflowStatus;
import java.util.UUID;

record StatusResponse(UUID id, String name, StatusCategory category) {

    static StatusResponse of(WorkflowStatus status) {
        return new StatusResponse(status.id().value(), status.name(), status.category());
    }
}
