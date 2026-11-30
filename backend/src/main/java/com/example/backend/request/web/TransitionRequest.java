package com.example.backend.request.web;

import com.example.backend.workflow.domain.StatusId;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

record TransitionRequest(@NotNull UUID statusId) {

    StatusId status() {
        return new StatusId(statusId);
    }
}
