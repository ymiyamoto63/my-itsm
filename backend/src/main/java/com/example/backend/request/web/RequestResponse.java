package com.example.backend.request.web;

import com.example.backend.identity.domain.User;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.ReporterAction;
import com.example.backend.request.domain.RequestStatus;
import com.example.backend.request.domain.ServiceRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record RequestResponse(
        String key,
        String projectKey,
        String requestTypeName,
        String summary,
        String details,
        List<Answer> answers,
        RequestStatus status,
        List<RequestStatus> nextStatuses,
        List<ReporterAction> reporterActions,
        Priority priority,
        ParticipantResponse reporter,
        @Nullable ParticipantResponse assignee,
        @Nullable SharedWith sharedWith,
        Instant createdAt,
        Instant updatedAt) {

    record Answer(UUID fieldId, String label, String value) {}

    record SharedWith(UUID id, String name) {}

    static RequestResponse of(ServiceRequest request, User viewer) {
        return new RequestResponse(
                request.key().value(),
                request.key().project().value(),
                request.requestTypeName(),
                request.content().summary(),
                request.content().details(),
                request.content().answers().stream()
                        .map(answer -> new Answer(answer.fieldId().value(), answer.label(), answer.value()))
                        .toList(),
                request.status(),
                request.status().next().stream().sorted().toList(),
                request.reporterActionsFor(viewer).stream().sorted().toList(),
                request.priority(),
                ParticipantResponse.of(request.reporter()),
                ParticipantResponse.ofNullable(request.assignee()),
                request.sharedWith() == null
                        ? null
                        : new SharedWith(
                                request.sharedWith().id().value(),
                                request.sharedWith().name()),
                request.createdAt(),
                request.updatedAt());
    }
}
