package com.example.backend.servicedesk.slagoal.application;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.servicedesk.slagoal.domain.PlanSlaEntry;
import com.example.backend.servicedesk.slagoal.domain.PlanSlaSettings;
import java.util.List;
import java.util.Optional;

public interface PlanSlaStore {

    List<PlanSlaEntry> findByProject(ProjectId project);

    default Optional<PlanSlaEntry> find(ProjectId project, ServicePlanId plan) {
        return findByProject(project).stream()
                .filter(entry -> entry.plan().equals(plan))
                .findFirst();
    }

    void save(ServicePlanId plan, PlanSlaSettings settings);
}
