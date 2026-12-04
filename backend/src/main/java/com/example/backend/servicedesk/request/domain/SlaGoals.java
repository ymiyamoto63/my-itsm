package com.example.backend.servicedesk.request.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public record SlaGoals(List<SlaGoal> goals) {

    public static final SlaGoals NONE = new SlaGoals(List.of());

    public SlaGoals {
        if (goals.stream()
                        .map(goal -> List.of(goal.metric(), goal.priority()))
                        .distinct()
                        .count()
                != goals.size()) {
            throw new InvalidInputException("an SLA goal appears twice");
        }
        goals = goals.stream()
                .sorted(Comparator.comparing(SlaGoal::metric).thenComparing(SlaGoal::priority))
                .toList();
    }

    public static SlaGoals standard() {
        return new SlaGoals(Arrays.stream(Priority.values())
                .flatMap(priority -> Stream.of(
                        new SlaGoal(SlaMetric.FIRST_RESPONSE, priority, standardFirstResponse(priority)),
                        new SlaGoal(SlaMetric.RESOLUTION, priority, standardResolution(priority))))
                .toList());
    }

    private static Duration standardFirstResponse(Priority priority) {
        return switch (priority) {
            case HIGHEST -> Duration.ofMinutes(30);
            case HIGH -> Duration.ofHours(1);
            case MEDIUM -> Duration.ofHours(4);
            case LOW -> Duration.ofHours(8);
            case LOWEST -> Duration.ofHours(16);
        };
    }

    private static Duration standardResolution(Priority priority) {
        return switch (priority) {
            case HIGHEST -> Duration.ofHours(4);
            case HIGH -> Duration.ofHours(8);
            case MEDIUM -> Duration.ofHours(16);
            case LOW -> Duration.ofHours(40);
            case LOWEST -> Duration.ofHours(80);
        };
    }

    public SlaGoals overriddenBy(SlaGoals overrides) {
        return new SlaGoals(Stream.concat(
                        overrides.goals().stream(),
                        goals.stream()
                                .filter(goal -> overrides
                                        .targetFor(goal.metric(), goal.priority())
                                        .isEmpty()))
                .toList());
    }

    public Optional<Duration> targetFor(SlaMetric metric, Priority priority) {
        return goals.stream()
                .filter(goal -> goal.metric() == metric && goal.priority() == priority)
                .map(SlaGoal::target)
                .findFirst();
    }
}
