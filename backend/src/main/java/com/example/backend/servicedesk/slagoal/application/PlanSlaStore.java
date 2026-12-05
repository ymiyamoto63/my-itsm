package com.example.backend.servicedesk.slagoal.application;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.servicedesk.slagoal.domain.PlanSlaEntry;
import com.example.backend.servicedesk.slagoal.domain.PlanSlaSettings;
import java.util.List;
import java.util.Optional;

public interface PlanSlaStore {

    List<PlanSlaEntry> findByItService(ItServiceId itService);

    default Optional<PlanSlaEntry> find(ItServiceId itService, ServicePlanId plan) {
        return findByItService(itService).stream()
                .filter(entry -> entry.plan().equals(plan))
                .findFirst();
    }

    void save(ServicePlanId plan, PlanSlaSettings settings);
}
