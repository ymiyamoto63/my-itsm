package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.FieldKind;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.platform.organization.domain.CustomerScope;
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
        String itServiceKey,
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
        @Nullable CustomerScope sharedWith,
        List<ParticipantResponse> participants,
        @Nullable Approval approval,
        @Nullable ChangePlanResponse changePlan,
        List<String> labels,
        Instant createdAt,
        Instant updatedAt,
        @Nullable Origin origin) {

    record Origin(
            String key,
            @Nullable String reporter,
            @Nullable String customer,
            @Nullable String assignee) {}

    record Answer(UUID fieldId, String label, FieldKind kind, String value) {}

    record OrganizationRef(UUID id, String name) {}

    record Team(UUID id, String name) {}

    record ChangePlanResponse(ChangeRisk risk, Instant start, Instant end) {}

    record Delegation(UUID approverId, ParticipantResponse delegate) {}

    record Approval(
            List<ParticipantResponse> approvers,
            List<ParticipantResponse> approvedBy,
            List<Delegation> delegations,
            int needed,
            boolean awaitsYou) {}

    static RequestResponse of(ServiceRequest request, User viewer) {
        return new RequestResponse(
                request.key().value(),
                request.key().itService().value(),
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
                request.sharedWith(),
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
                                request.approval().delegations().stream()
                                        .map(delegation -> new Delegation(
                                                delegation.delegator().value(),
                                                ParticipantResponse.of(delegation.delegate())))
                                        .toList(),
                                request.approval().needed(),
                                request.approval().awaits(viewer)),
                request.changePlan() == null || !viewer.role().isStaff()
                        ? null
                        : new ChangePlanResponse(
                                request.changePlan().risk(),
                                request.changePlan().start(),
                                request.changePlan().end()),
                viewer.role().isStaff() ? request.labels().names() : List.of(),
                request.createdAt(),
                request.updatedAt(),
                request.origin() == null || !viewer.role().isStaff()
                        ? null
                        : new Origin(
                                request.origin().key(),
                                request.origin().reporter(),
                                request.origin().customer(),
                                request.origin().assignee()));
    }
}
