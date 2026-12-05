package com.example.backend.servicedesk.sla.domain;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;

public record PlanSlaEntry(ServicePlanId plan, String planName, String serviceName, PlanSla settings) {

    public String subject() {
        return serviceName + " / " + planName;
    }

    public PlanSlaEntry with(PlanSla changed) {
        return new PlanSlaEntry(plan, planName, serviceName, changed);
    }
}
