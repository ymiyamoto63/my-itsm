package com.example.backend.servicedesk.sla.domain;

import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public record MetricGoals(Map<SlaMetricId, Map<Priority, Duration>> goals) {

    public static final MetricGoals NONE = new MetricGoals(Map.of());

    public MetricGoals {
        goals.values().forEach(byPriority -> byPriority.values().forEach(SlaMetric::checkGoal));
        goals = Map.copyOf(goals);
    }

    public void requireMetricsAmong(List<SlaMetric> metrics) {
        Set<SlaMetricId> known =
                metrics.stream().map(SlaMetric::id).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!known.containsAll(goals.keySet())) {
            throw new InvalidInputException("SLA goals may only name SLA metrics of the service");
        }
    }

    public SlaMetric applyTo(SlaMetric metric) {
        return metric.id() == null ? metric : metric.withGoals(goals.getOrDefault(metric.id(), Map.of()));
    }
}
