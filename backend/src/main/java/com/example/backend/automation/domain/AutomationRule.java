package com.example.backend.automation.domain;

import com.example.backend.request.domain.ServiceRequest;
import java.util.List;

public record AutomationRule(
        RuleId id, String name, boolean enabled, Trigger trigger, Conditions conditions, List<RuleAction> actions) {

    public AutomationRule {
        actions = List.copyOf(actions);
    }

    public boolean firesOn(Trigger event, ServiceRequest request) {
        return enabled && trigger == event && conditions.matches(request);
    }
}
