package com.example.backend.servicedesk.slagoal.domain;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;

public record PlanSlaEntry(ServicePlanId plan, String planName, String serviceName, PlanSlaSettings settings) {

    public String subject() {
        return serviceName + " / " + planName;
    }

    public PlanSlaEntry with(PlanSlaSettings changed) {
        return new PlanSlaEntry(plan, planName, serviceName, changed);
    }
}
