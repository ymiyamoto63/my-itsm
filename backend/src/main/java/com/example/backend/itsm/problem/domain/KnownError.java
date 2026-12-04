package com.example.backend.itsm.problem.domain;

import com.example.backend.servicedesk.request.domain.ServiceRequest;
import org.jspecify.annotations.Nullable;

public record KnownError(
        ServiceRequest problem,
        ProblemRecord record,
        @Nullable ServiceRequest fixChange) {}
