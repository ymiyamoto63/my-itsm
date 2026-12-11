package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.platform.workflow.domain.StatusLabel;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public final class TestRequests {

    private TestRequests() {}

    public static WorkflowStatus status(StatusCategory category) {
        return new WorkflowStatus(new StatusId(UUID.randomUUID()), category.name(), category);
    }

    public static StatusLabel label(StatusCategory category) {
        return new StatusLabel(category.name(), category);
    }

    public static ServiceRequest request(
            RequestKey key,
            WorkflowStatus status,
            Priority priority,
            Participant reporter,
            @Nullable Participant assignee,
            Instant createdAt) {
        return request(key, status, priority, reporter, assignee, createdAt, WorkCategory.SERVICE_REQUEST);
    }

    public static ServiceRequest request(
            RequestKey key,
            WorkflowStatus status,
            Priority priority,
            Participant reporter,
            @Nullable Participant assignee,
            Instant createdAt,
            WorkCategory category) {
        return new ServiceRequest(
                new RequestId(UUID.randomUUID()),
                key,
                null,
                "相談",
                category,
                new RequestContent("PC が動かない", "", List.of()),
                status,
                List.of(),
                priority,
                reporter,
                List.of(),
                assignee,
                null,
                null,
                List.of(),
                null,
                null,
                Labels.of(List.of()),
                createdAt,
                createdAt,
                null);
    }

    public static ServiceRequest awaitingApprovalBy(ServiceRequest request, Participant approver) {
        return new ServiceRequest(
                request.id(),
                request.key(),
                request.requestTypeId(),
                request.requestTypeName(),
                request.workCategory(),
                request.content(),
                request.status(),
                request.nextStatuses(),
                request.priority(),
                request.reporter(),
                request.reporterOrganizations(),
                request.assignee(),
                request.team(),
                request.sharedWith(),
                request.participants(),
                new PendingApproval(
                        List.of(approver),
                        List.of(),
                        Set.of(),
                        List.of(),
                        1,
                        status(StatusCategory.IN_PROGRESS),
                        status(StatusCategory.RESOLVED)),
                request.changePlan(),
                Labels.of(List.of()),
                request.createdAt(),
                request.updatedAt(),
                request.origin());
    }

    public static ServiceRequest planned(ServiceRequest request, ChangePlan plan) {
        return new ServiceRequest(
                request.id(),
                request.key(),
                request.requestTypeId(),
                request.requestTypeName(),
                WorkCategory.CHANGE,
                request.content(),
                request.status(),
                request.nextStatuses(),
                request.priority(),
                request.reporter(),
                request.reporterOrganizations(),
                request.assignee(),
                request.team(),
                request.sharedWith(),
                request.participants(),
                request.approval(),
                plan,
                Labels.of(List.of()),
                request.createdAt(),
                request.updatedAt(),
                request.origin());
    }

    public static ServiceRequest withParticipants(ServiceRequest request, List<Participant> participants) {
        return new ServiceRequest(
                request.id(),
                request.key(),
                request.requestTypeId(),
                request.requestTypeName(),
                request.workCategory(),
                request.content(),
                request.status(),
                request.nextStatuses(),
                request.priority(),
                request.reporter(),
                request.reporterOrganizations(),
                request.assignee(),
                request.team(),
                request.sharedWith(),
                participants,
                request.approval(),
                request.changePlan(),
                Labels.of(List.of()),
                request.createdAt(),
                request.updatedAt(),
                request.origin());
    }
}
