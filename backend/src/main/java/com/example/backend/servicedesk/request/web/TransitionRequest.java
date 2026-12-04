package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.workflow.domain.StatusId;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

record TransitionRequest(@NotNull UUID statusId) {

    StatusId status() {
        return new StatusId(statusId);
    }
}
