package com.example.backend.itsm.majorincident.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record MajorIncident(
        RequestKey request,
        Participant declaredBy,
        Instant declaredAt,
        @Nullable Review review) {}
