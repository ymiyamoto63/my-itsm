package com.example.backend.servicedesk.slagoal.application;

import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import com.example.backend.servicedesk.request.domain.SlaMetric;
import com.example.backend.shared.domain.SettingChange;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

final class GoalChanges {

    private GoalChanges() {}

    static List<SettingChange> between(SlaGoals before, SlaGoals after) {
        Map<String, String> targetsBefore = targets(before);
        Map<String, String> targetsAfter = targets(after);
        return Arrays.stream(SlaMetric.values())
                .flatMap(metric -> Arrays.stream(Priority.values()).map(priority -> goalName(metric, priority)))
                .map(goal -> new SettingChange(
                        goal, targetsBefore.getOrDefault(goal, ""), targetsAfter.getOrDefault(goal, "")))
                .filter(change -> !change.before().equals(change.after()))
                .toList();
    }

    private static String goalName(SlaMetric metric, Priority priority) {
        return "sla." + metric.name() + "." + priority.name();
    }

    private static Map<String, String> targets(SlaGoals slaGoals) {
        return slaGoals.goals().stream()
                .collect(Collectors.toMap(
                        goal -> goalName(goal.metric(), goal.priority()),
                        goal -> String.valueOf(goal.target().toMinutes())));
    }
}
