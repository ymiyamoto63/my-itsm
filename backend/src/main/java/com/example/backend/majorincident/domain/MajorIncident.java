package com.example.backend.majorincident.domain;

import com.example.backend.identity.domain.Participant;
import com.example.backend.request.domain.RequestKey;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record MajorIncident(
        RequestKey request,
        Participant declaredBy,
        Instant declaredAt,
        @Nullable Review review) {}
