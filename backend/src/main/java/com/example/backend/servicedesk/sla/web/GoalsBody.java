package com.example.backend.servicedesk.sla.web;

import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.sla.domain.MetricGoals;
import com.example.backend.servicedesk.sla.domain.SlaMetricId;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

record GoalsBody(@NotNull List<@NotNull @Valid Goal> goals) {

    record Goal(@NotNull UUID metricId, @NotNull Priority priority, long targetMinutes) {}

    MetricGoals toGoals() {
        return toGoals(goals);
    }

    static MetricGoals toGoals(List<Goal> goals) {
        if (goals.stream()
                        .map(goal -> List.of(goal.metricId(), goal.priority()))
                        .distinct()
                        .count()
                != goals.size()) {
            throw new InvalidInputException("an SLA goal appears twice");
        }
        return new MetricGoals(goals.stream()
                .collect(Collectors.groupingBy(
                        goal -> new SlaMetricId(goal.metricId()),
                        Collectors.toMap(Goal::priority, goal -> Duration.ofMinutes(goal.targetMinutes())))));
    }

    static List<Goal> of(MetricGoals goals) {
        return goals.goals().entrySet().stream()
                .flatMap(metric -> metric.getValue().entrySet().stream()
                        .map(goal -> new Goal(
                                metric.getKey().value(),
                                goal.getKey(),
                                goal.getValue().toMinutes())))
                .sorted(Comparator.comparing(Goal::metricId).thenComparing(Goal::priority))
                .toList();
    }
}
