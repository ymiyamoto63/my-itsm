package com.example.backend.integration.automation.domain;

import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.SlaClock;
import java.time.Duration;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record AutomationRule(
        RuleId id,
        String name,
        boolean enabled,
        Trigger trigger,
        @Nullable Delay delay,
        Conditions conditions,
        List<RuleAction> actions) {

    public AutomationRule {
        actions = List.copyOf(actions);
    }

    public boolean firesOn(Trigger event, ServiceRequest request) {
        return enabled && trigger == event && conditions.matches(request);
    }

    public boolean isDueFor(List<SlaClock> clocks) {
        return delay instanceof Delay.Elapsed(Duration left)
                && clocks.stream()
                        .filter(clock -> clock.phase() == SlaClock.Phase.RUNNING)
                        .anyMatch(clock -> clock.remaining().compareTo(left) <= 0);
    }
}
