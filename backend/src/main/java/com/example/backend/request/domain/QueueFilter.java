package com.example.backend.request.domain;

import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestTypeId;
import java.util.Set;

public record QueueFilter(
        Set<ProjectKey> projects,
        Set<RequestTypeId> requestTypes,
        Set<StatusCategory> statuses,
        Set<Priority> priorities,
        AssigneeFilter assignees,
        SlaCondition sla) {

    public QueueFilter {
        projects = Set.copyOf(projects);
        requestTypes = Set.copyOf(requestTypes);
        statuses = Set.copyOf(statuses);
        priorities = Set.copyOf(priorities);
    }
}
