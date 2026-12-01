package com.example.backend.automation.domain;

import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.project.domain.WorkCategory;
import com.example.backend.request.domain.Labels;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.workflow.domain.StatusId;
import java.util.Set;

public record Conditions(
        Set<RequestTypeId> requestTypes,
        Set<Priority> priorities,
        Set<StatusId> statuses,
        Set<WorkCategory> workCategories,
        Labels labels,
        AssigneePresence assignee) {

    public Conditions {
        requestTypes = Set.copyOf(requestTypes);
        priorities = Set.copyOf(priorities);
        statuses = Set.copyOf(statuses);
        workCategories = Set.copyOf(workCategories);
    }

    public boolean matches(ServiceRequest request) {
        return (requestTypes.isEmpty()
                        || (request.requestTypeId() != null && requestTypes.contains(request.requestTypeId())))
                && (priorities.isEmpty() || priorities.contains(request.priority()))
                && (statuses.isEmpty() || statuses.contains(request.status().id()))
                && (workCategories.isEmpty() || workCategories.contains(request.workCategory()))
                && (labels.values().isEmpty()
                        || request.labels().values().stream().anyMatch(labels.values()::contains))
                && assignee.matches(request.assignee());
    }
}
