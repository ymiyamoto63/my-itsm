package com.example.backend.servicedesk.request.domain;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.shared.domain.SearchTerms;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public record QueueFilter(
        Set<ItServiceKey> itServices,
        Set<RequestTypeId> requestTypes,
        Set<WorkCategory> workCategories,
        Set<StatusCategory> statuses,
        Set<Priority> priorities,
        AssigneeFilter assignees,
        Set<TeamId> teams,
        Set<OrganizationId> organizations,
        Set<ServicePlanId> plans,
        SlaCondition sla,
        Set<Label> labels,
        SearchTerms text,
        SearchTerms reporter,
        @Nullable DayCount createdWithin,
        @Nullable DayCount notUpdatedFor,
        QueueOrder order) {

    public QueueFilter {
        itServices = Set.copyOf(itServices);
        requestTypes = Set.copyOf(requestTypes);
        workCategories = Set.copyOf(workCategories);
        statuses = Set.copyOf(statuses);
        priorities = Set.copyOf(priorities);
        teams = Set.copyOf(teams);
        organizations = Set.copyOf(organizations);
        plans = Set.copyOf(plans);
        labels = Set.copyOf(labels);
    }
}
