package com.example.backend.servicedesk.request.web;

import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.SlaGoal;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import com.example.backend.servicedesk.request.domain.SlaMetric;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.List;

record SlaGoalsBody(@NotNull List<@NotNull @Valid Goal> goals) {

    record Goal(@NotNull SlaMetric metric, @NotNull Priority priority, long targetMinutes) {}

    SlaGoals toGoals() {
        return new SlaGoals(goals.stream()
                .map(goal -> new SlaGoal(goal.metric(), goal.priority(), Duration.ofMinutes(goal.targetMinutes())))
                .toList());
    }

    static SlaGoalsBody of(SlaGoals goals) {
        return new SlaGoalsBody(goals.goals().stream()
                .map(goal ->
                        new Goal(goal.metric(), goal.priority(), goal.target().toMinutes()))
                .toList());
    }
}
