package com.example.backend.servicedesk.sla.application;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.sla.domain.PlanSla;
import com.example.backend.servicedesk.sla.domain.PlanSlaEntry;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface PlanSlaStore {

    List<PlanSlaEntry> findByItService(ItServiceId itService);

    default Optional<PlanSlaEntry> find(ItServiceId itService, ServicePlanId plan) {
        return findByItService(itService).stream()
                .filter(entry -> entry.plan().equals(plan))
                .findFirst();
    }

    void save(ServicePlanId plan, PlanSla settings);

    Map<RequestId, PlanSla> findFor(Collection<RequestId> requests);
}
