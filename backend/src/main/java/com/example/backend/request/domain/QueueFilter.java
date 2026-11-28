package com.example.backend.request.domain;

import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.project.domain.WorkCategory;
import java.util.Set;

public record QueueFilter(
        Set<ProjectKey> projects,
        Set<RequestTypeId> requestTypes,
        Set<WorkCategory> workCategories,
        Set<StatusCategory> statuses,
        Set<Priority> priorities,
        AssigneeFilter assignees,
        SlaCondition sla) {

    public QueueFilter {
        projects = Set.copyOf(projects);
        requestTypes = Set.copyOf(requestTypes);
        workCategories = Set.copyOf(workCategories);
        statuses = Set.copyOf(statuses);
        priorities = Set.copyOf(priorities);
    }
}
