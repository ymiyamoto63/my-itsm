package com.example.backend.servicedesk.request.web;

import com.example.backend.servicedesk.request.domain.ChangePlan;
import com.example.backend.servicedesk.request.domain.ChangeRisk;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

record ChangePlanRequest(
        @NotNull ChangeRisk risk,
        @NotNull Instant start,
        @NotNull Instant end) {

    ChangePlan plan() {
        return new ChangePlan(risk, start, end);
    }
}
