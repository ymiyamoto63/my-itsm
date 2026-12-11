package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.team.domain.TeamRef;
import com.example.backend.platform.workflow.domain.ApprovalScope;
import com.example.backend.platform.workflow.domain.ReporterAction;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public record ServiceRequest(
        RequestId id,
        RequestKey key,
        @Nullable RequestTypeId requestTypeId,
        String requestTypeName,
        WorkCategory workCategory,
        RequestContent content,
        WorkflowStatus status,
        List<WorkflowStatus> nextStatuses,
        Priority priority,
        Participant reporter,
        List<Organization> reporterOrganizations,
        @Nullable Participant assignee,
        @Nullable TeamRef team,
        @Nullable CustomerScope sharedWith,
        List<Participant> participants,
        @Nullable PendingApproval approval,
        @Nullable ChangePlan changePlan,
        Labels labels,
        Instant createdAt,
        Instant updatedAt,
        @Nullable ImportedOrigin origin) {

    public static final int MAX_PARTICIPANTS = 20;

    public ServiceRequest {
        nextStatuses = List.copyOf(nextStatuses);
        reporterOrganizations = List.copyOf(reporterOrganizations);
        participants = List.copyOf(participants);
    }

    public boolean isImported() {
        return origin != null;
    }

    public boolean fallsUnder(ApprovalScope scope) {
        return switch (scope) {
            case EVERY_REQUEST -> true;
            case HIGH_RISK_CHANGES -> changePlan != null && changePlan.risk() == ChangeRisk.HIGH;
        };
    }

    public boolean isVisibleTo(User viewer, Memberships memberships) {
        return viewer.role().isStaff()
                || isReportedBy(viewer)
                || participates(viewer)
                || (sharedWith != null && memberships.include(sharedWith.ref()))
                || (approval != null && approval.involves(viewer));
    }

    public boolean isReportedBy(User viewer) {
        return reporter.id().equals(viewer.id());
    }

    public boolean mayTakePart(User customer, Memberships reporters, Memberships customers, boolean served) {
        return !customer.role().isStaff()
                && !isReportedBy(customer)
                && served
                && reporters.sharesACompanyWith(customers);
    }

    public boolean hasRoomForParticipants(int adding) {
        return participants.size() + adding <= MAX_PARTICIPANTS;
    }

    public boolean mayChoosePeopleBy(User actor) {
        return actor.role().isStaff() || isReportedBy(actor);
    }

    public boolean participates(User viewer) {
        return participants.stream().anyMatch(participant -> participant.id().equals(viewer.id()));
    }

    public Set<ReporterAction> reporterActionsFor(User viewer) {
        Set<ReporterAction> actions = EnumSet.noneOf(ReporterAction.class);
        status.category().reporterActions().stream()
                .filter(action -> mayTake(viewer, action))
                .forEach(actions::add);
        return actions;
    }

    public boolean mayTake(User viewer, ReporterAction action) {
        return isReportedBy(viewer)
                || (action == ReporterAction.REPLY
                        && !viewer.role().isStaff()
                        && (sharedWith != null
                                || participates(viewer)
                                || (approval != null && approval.involves(viewer))));
    }
}
