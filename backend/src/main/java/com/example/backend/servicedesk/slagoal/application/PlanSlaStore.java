package com.example.backend.servicedesk.slagoal.application;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.servicedesk.slagoal.domain.PlanSlaEntry;
import com.example.backend.servicedesk.slagoal.domain.PlanSlaSettings;
import java.util.List;
import java.util.Optional;

public interface PlanSlaStore {

    List<PlanSlaEntry> findBySupportDesk(SupportDeskId supportDesk);

    default Optional<PlanSlaEntry> find(SupportDeskId supportDesk, ServicePlanId plan) {
        return findBySupportDesk(supportDesk).stream()
                .filter(entry -> entry.plan().equals(plan))
                .findFirst();
    }

    void save(ServicePlanId plan, PlanSlaSettings settings);
}
