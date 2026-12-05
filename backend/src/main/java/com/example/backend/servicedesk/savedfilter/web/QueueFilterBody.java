package com.example.backend.servicedesk.savedfilter.web;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.supportdesk.domain.WorkCategory;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.AssigneeFilter;
import com.example.backend.servicedesk.request.domain.DayCount;
import com.example.backend.servicedesk.request.domain.Label;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.QueueFilter;
import com.example.backend.servicedesk.request.domain.QueueOrder;
import com.example.backend.servicedesk.request.domain.SlaCondition;
import com.example.backend.shared.domain.SearchTerms;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

record QueueFilterBody(
        @NotNull List<@NotNull String> supportDesks,
        @NotNull List<@NotNull UUID> requestTypes,
        @NotNull List<@NotNull WorkCategory> workCategories,
        @NotNull List<@NotNull StatusCategory> statuses,
        @NotNull List<@NotNull Priority> priorities,
        @NotNull @Valid Assignees assignees,
        @NotNull List<@NotNull UUID> teams,
        @NotNull List<@NotNull UUID> organizations,
        @NotNull List<@NotNull UUID> plans,
        @NotNull SlaCondition sla,
        @NotNull List<@NotNull String> labels,
        @NotNull String text,
        @NotNull String reporter,
        @Nullable Integer createdWithinDays,
        @Nullable Integer notUpdatedForDays,
        @NotNull QueueOrder order) {

    record Assignees(
            boolean me, boolean unassigned, @NotNull List<@NotNull UUID> users) {}

    static QueueFilterBody of(QueueFilter filter) {
        return new QueueFilterBody(
                filter.supportDesks().stream()
                        .map(SupportDeskKey::value)
                        .sorted()
                        .toList(),
                filter.requestTypes().stream()
                        .map(RequestTypeId::value)
                        .sorted()
                        .toList(),
                filter.workCategories().stream().sorted().toList(),
                filter.statuses().stream().sorted().toList(),
                filter.priorities().stream().sorted().toList(),
                new Assignees(
                        filter.assignees().me(),
                        filter.assignees().unassigned(),
                        filter.assignees().users().stream()
                                .map(UserId::value)
                                .sorted()
                                .toList()),
                filter.teams().stream().map(TeamId::value).sorted().toList(),
                filter.organizations().stream()
                        .map(OrganizationId::value)
                        .sorted()
                        .toList(),
                filter.plans().stream().map(ServicePlanId::value).sorted().toList(),
                filter.sla(),
                filter.labels().stream().map(Label::value).sorted().toList(),
                filter.text().query(),
                filter.reporter().query(),
                filter.createdWithin() == null ? null : filter.createdWithin().days(),
                filter.notUpdatedFor() == null ? null : filter.notUpdatedFor().days(),
                filter.order());
    }

    QueueFilter toFilter() {
        return new QueueFilter(
                supportDesks.stream().map(SupportDeskKey::new).collect(Collectors.toSet()),
                requestTypes.stream().map(RequestTypeId::new).collect(Collectors.toSet()),
                Set.copyOf(workCategories),
                Set.copyOf(statuses),
                Set.copyOf(priorities),
                new AssigneeFilter(
                        assignees.me(),
                        assignees.unassigned(),
                        assignees.users().stream().map(UserId::new).collect(Collectors.toSet())),
                teams.stream().map(TeamId::new).collect(Collectors.toSet()),
                organizations.stream().map(OrganizationId::new).collect(Collectors.toSet()),
                plans.stream().map(ServicePlanId::new).collect(Collectors.toSet()),
                sla,
                labels.stream().map(Label::new).collect(Collectors.toSet()),
                new SearchTerms(text),
                new SearchTerms(reporter),
                createdWithinDays == null ? null : new DayCount(createdWithinDays),
                notUpdatedForDays == null ? null : new DayCount(notUpdatedForDays),
                order);
    }
}
