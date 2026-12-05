package com.example.backend.configuration.servicecatalog.application;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanDraft;
import com.example.backend.platform.itservice.domain.ItServiceCreated;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class StandardPlan {

    private final ServicePlans plans;

    StandardPlan(ServicePlans plans) {
        this.plans = plans;
    }

    @EventListener
    void give(ItServiceCreated event) {
        plans.insert(event.itService().id(), ServicePlanDraft.standard());
    }
}
