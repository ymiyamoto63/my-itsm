package com.example.backend.request.domain;

import com.example.backend.identity.domain.User;
import com.example.backend.organization.domain.Organization;
import com.example.backend.organization.domain.OrganizationId;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.project.domain.WorkCategory;
import java.time.Instant;
import java.util.Collection;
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
        @Nullable Participant assignee,
        @Nullable Organization sharedWith,
        @Nullable PendingApproval approval,
        @Nullable RequestKey problem,
        @Nullable ChangePlan changePlan,
        Instant createdAt,
        Instant updatedAt) {

    public ServiceRequest {
        nextStatuses = List.copyOf(nextStatuses);
    }

    public boolean isVisibleTo(User viewer, Collection<OrganizationId> viewerOrganizations) {
        return viewer.role().isStaff()
                || isReportedBy(viewer)
                || (sharedWith != null && viewerOrganizations.contains(sharedWith.id()))
                || (approval != null && approval.awaits(viewer));
    }

    public boolean isReportedBy(User viewer) {
        return reporter.id().equals(viewer.id());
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
                        && (sharedWith != null || (approval != null && approval.awaits(viewer))));
    }
}
