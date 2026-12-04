package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import java.util.UUID;

record StatusResponse(UUID id, String name, StatusCategory category) {

    static StatusResponse of(WorkflowStatus status) {
        return new StatusResponse(status.id().value(), status.name(), status.category());
    }
}
