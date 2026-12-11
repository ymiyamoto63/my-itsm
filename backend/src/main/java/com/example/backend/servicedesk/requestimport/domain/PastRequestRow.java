package com.example.backend.servicedesk.requestimport.domain;

import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.Priority;
import org.jspecify.annotations.Nullable;

public record PastRequestRow(
        String originalKey,
        String summary,
        String details,
        @Nullable RequestTypeId requestType,
        Priority priority,
        String createdAt,
        String closedAt,
        String originalReporter,
        String originalCustomer,
        String originalAssignee,
        String log) {}
