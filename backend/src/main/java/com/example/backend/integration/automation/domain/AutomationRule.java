package com.example.backend.integration.automation.domain;

import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.slametric.domain.CustomSlaClock;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

public record AutomationRule(
        RuleId id,
        String name,
        boolean enabled,
        Trigger trigger,
        @Nullable Duration delay,
        Conditions conditions,
        List<RuleAction> actions) {

    public AutomationRule {
        actions = List.copyOf(actions);
    }

    public boolean firesOn(Trigger event, ServiceRequest request) {
        return enabled && trigger == event && conditions.matches(request);
    }

    public boolean isDueFor(List<SlaClock> clocks, List<CustomSlaClock> customClocks) {
        return delay != null
                && Stream.concat(
                                clocks.stream()
                                        .filter(clock -> clock.phase() == SlaClock.Phase.RUNNING)
                                        .map(SlaClock::remaining),
                                customClocks.stream()
                                        .filter(clock -> clock.phase() == SlaClock.Phase.RUNNING)
                                        .map(CustomSlaClock::remaining))
                        .anyMatch(remaining -> remaining.compareTo(delay) <= 0);
    }
}
