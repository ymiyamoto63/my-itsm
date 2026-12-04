package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.domain.FieldKind;
import com.example.backend.platform.project.domain.WorkCategory;
import com.example.backend.platform.workflow.domain.ReporterAction;
import com.example.backend.servicedesk.request.domain.ChangeRisk;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record RequestResponse(
        String key,
        String projectKey,
        String requestTypeName,
        WorkCategory workCategory,
        String summary,
        String details,
        List<Answer> answers,
        StatusResponse status,
        List<StatusResponse> nextStatuses,
        List<ReporterAction> reporterActions,
        Priority priority,
        ParticipantResponse reporter,
        List<OrganizationRef> reporterOrganizations,
        @Nullable ParticipantResponse assignee,
        @Nullable Team team,
        @Nullable OrganizationRef sharedWith,
        List<ParticipantResponse> participants,
        @Nullable Approval approval,
        @Nullable String problem,
        @Nullable ChangePlanResponse changePlan,
        List<String> labels,
        Instant createdAt,
        Instant updatedAt) {

    record Answer(UUID fieldId, String label, FieldKind kind, String value) {}

    record OrganizationRef(UUID id, String name) {}

    record Team(UUID id, String name) {}

    record ChangePlanResponse(ChangeRisk risk, Instant start, Instant end) {}

    record Approval(
            List<ParticipantResponse> approvers, List<ParticipantResponse> approvedBy, int needed, boolean awaitsYou) {}

    static RequestResponse of(ServiceRequest request, User viewer) {
        return new RequestResponse(
                request.key().value(),
                request.key().project().value(),
                request.requestTypeName(),
                request.workCategory(),
                request.content().summary(),
                request.content().details(),
                request.content().answers().stream()
                        .map(answer ->
                                new Answer(answer.fieldId().value(), answer.label(), answer.kind(), answer.value()))
                        .toList(),
                StatusResponse.of(request.status()),
                request.nextStatuses().stream().map(StatusResponse::of).toList(),
                request.reporterActionsFor(viewer).stream().sorted().toList(),
                request.priority(),
                ParticipantResponse.of(request.reporter()),
                viewer.role().isStaff()
                        ? request.reporterOrganizations().stream()
                                .map(organization ->
                                        new OrganizationRef(organization.id().value(), organization.name()))
                                .toList()
                        : List.of(),
                ParticipantResponse.ofNullable(request.assignee()),
                request.team() == null || !viewer.role().isStaff()
                        ? null
                        : new Team(request.team().id().value(), request.team().name()),
                request.sharedWith() == null
                        ? null
                        : new OrganizationRef(
                                request.sharedWith().id().value(),
                                request.sharedWith().name()),
                request.participants().stream().map(ParticipantResponse::of).toList(),
                request.approval() == null
                        ? null
                        : new Approval(
                                request.approval().approvers().stream()
                                        .map(ParticipantResponse::of)
                                        .toList(),
                                request.approval().approvedBy().stream()
                                        .map(ParticipantResponse::of)
                                        .toList(),
                                request.approval().needed(),
                                request.approval().awaits(viewer)),
                request.problem() == null || !viewer.role().isStaff()
                        ? null
                        : request.problem().value(),
                request.changePlan() == null || !viewer.role().isStaff()
                        ? null
                        : new ChangePlanResponse(
                                request.changePlan().risk(),
                                request.changePlan().start(),
                                request.changePlan().end()),
                viewer.role().isStaff() ? request.labels().names() : List.of(),
                request.createdAt(),
                request.updatedAt());
    }
}
