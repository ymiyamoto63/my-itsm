package com.example.backend.problem.domain;

import com.example.backend.request.domain.ServiceRequest;
import org.jspecify.annotations.Nullable;

public record KnownError(
        ServiceRequest problem,
        ProblemRecord record,
        @Nullable ServiceRequest fixChange) {}
