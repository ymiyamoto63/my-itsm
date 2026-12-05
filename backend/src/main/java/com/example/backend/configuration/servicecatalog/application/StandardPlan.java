package com.example.backend.configuration.servicecatalog.application;

import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanDraft;
import com.example.backend.platform.supportdesk.domain.SupportDeskCreated;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class StandardPlan {

    private final ServicePlans plans;

    StandardPlan(ServicePlans plans) {
        this.plans = plans;
    }

    @EventListener
    void give(SupportDeskCreated event) {
        plans.insert(new ItServiceId(event.supportDesk().id().value()), ServicePlanDraft.standard());
    }
}
