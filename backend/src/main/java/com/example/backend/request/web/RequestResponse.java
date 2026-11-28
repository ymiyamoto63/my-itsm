package com.example.backend.request.web;

import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestStatus;
import com.example.backend.request.domain.ServiceRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record RequestResponse(
        String key,
        String projectKey,
        @Nullable UUID requestTypeId,
        String requestTypeName,
        String summary,
        String details,
        List<Answer> answers,
        RequestStatus status,
        List<RequestStatus> nextStatuses,
        Priority priority,
        ParticipantResponse reporter,
        @Nullable ParticipantResponse assignee,
        Instant createdAt,
        Instant updatedAt) {

    record Answer(UUID fieldId, String label, String value) {}

    static RequestResponse of(ServiceRequest request) {
        return new RequestResponse(
                request.key().value(),
                request.key().project().value(),
                request.requestTypeId() == null ? null : request.requestTypeId().value(),
                request.requestTypeName(),
                request.content().summary(),
                request.content().details(),
                request.content().answers().stream()
                        .map(answer -> new Answer(answer.fieldId().value(), answer.label(), answer.value()))
                        .toList(),
                request.status(),
                request.status().next().stream().sorted().toList(),
                request.priority(),
                ParticipantResponse.of(request.reporter()),
                ParticipantResponse.ofNullable(request.assignee()),
                request.createdAt(),
                request.updatedAt());
    }
}
