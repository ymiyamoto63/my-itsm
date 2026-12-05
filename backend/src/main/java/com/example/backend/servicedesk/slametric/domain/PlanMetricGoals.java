package com.example.backend.servicedesk.slametric.domain;

import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.SlaGoal;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

public record PlanMetricGoals(Map<String, Map<Priority, Duration>> goals) {

    public static final PlanMetricGoals NONE = new PlanMetricGoals(Map.of());

    public PlanMetricGoals {
        goals.values().forEach(byPriority -> byPriority.values().forEach(SlaGoal::checkTarget));
        goals = Map.copyOf(goals);
    }

    public CustomSlaMetric applyTo(CustomSlaMetric metric) {
        Map<Priority, Duration> overrides = goals.getOrDefault(metric.name(), Map.of());
        if (overrides.isEmpty()) {
            return metric;
        }
        Map<Priority, Duration> merged = new HashMap<>(metric.goals());
        merged.putAll(overrides);
        return new CustomSlaMetric(metric.name(), metric.startsOn(), metric.stopsOn(), metric.pausedIn(), merged);
    }
}
