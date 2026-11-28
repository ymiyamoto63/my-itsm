package com.example.backend.request.domain;

import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.RequestTypeId;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record ServiceRequest(
        RequestId id,
        RequestKey key,
        @Nullable RequestTypeId requestTypeId,
        String requestTypeName,
        RequestContent content,
        RequestStatus status,
        UserId reporter,
        Instant createdAt) {}
