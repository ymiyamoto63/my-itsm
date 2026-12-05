package com.example.backend.servicedesk.slagoal.application;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.application.ProjectAdministration;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.workflow.domain.ProjectProcessChanged;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.slagoal.domain.PlanSlaEntry;
import com.example.backend.servicedesk.slagoal.domain.PlanSlaSettings;
import com.example.backend.servicedesk.slametric.application.CustomSlaMetrics;
import com.example.backend.servicedesk.slametric.domain.CustomSlaMetric;
import com.example.backend.servicedesk.slametric.domain.PlanMetricGoals;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class PlanSlaBook {

    private final ProjectAdministration projects;
    private final PlanSlaStore store;
    private final CustomSlaMetrics metrics;
    private final ApplicationEventPublisher events;

    public PlanSlaBook(
            ProjectAdministration projects,
            PlanSlaStore store,
            CustomSlaMetrics metrics,
            ApplicationEventPublisher events) {
        this.projects = projects;
        this.store = store;
        this.metrics = metrics;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<PlanSlaEntry> of(ProjectKey key) {
        return store.findByProject(projects.getProject(key).id());
    }

    @Transactional
    public PlanSlaEntry update(ProjectKey key, ServicePlanId plan, PlanSlaSettings settings, User actor) {
        ProjectId project = projects.getProject(key).id();
        PlanSlaEntry before = store.find(project, plan)
                .orElseThrow(() -> new NotFoundException("plan " + plan.value() + " is not handled by " + key.value()));
        Set<String> known = metrics.findByProject(project).stream()
                .map(CustomSlaMetric::name)
                .collect(Collectors.toSet());
        if (!known.containsAll(settings.metricGoals().goals().keySet())) {
            throw new InvalidInputException("plan goals may only name SLA metrics of " + key.value());
        }
        store.save(plan, settings);
        List<SettingChange> changes = changes(before.settings(), settings);
        if (!changes.isEmpty()) {
            events.publishEvent(new ProjectProcessChanged(
                    actor, key, before.subject(), ProjectProcessChanged.Part.SLA_GOALS, changes));
        }
        return before.with(settings);
    }

    private static List<SettingChange> changes(PlanSlaSettings before, PlanSlaSettings after) {
        List<SettingChange> changes = new ArrayList<>();
        changes.addAll(SettingChange.differences(new SettingChange("slaCalendar", calendar(before), calendar(after))));
        changes.addAll(GoalChanges.between(before.goals(), after.goals()));
        changes.addAll(SettingChange.differences(
                new SettingChange("slaMetricGoals", describe(before.metricGoals()), describe(after.metricGoals()))));
        return changes;
    }

    private static String calendar(PlanSlaSettings settings) {
        return settings.aroundTheClock() ? "ALWAYS" : "PROJECT";
    }

    private static String describe(PlanMetricGoals goals) {
        return new TreeMap<>(goals.goals())
                .entrySet().stream()
                        .map(metric -> metric.getKey() + ": " + describe(metric.getValue()))
                        .collect(Collectors.joining("、"));
    }

    private static String describe(Map<Priority, Duration> byPriority) {
        Map<Priority, Duration> ordered = new EnumMap<>(Priority.class);
        ordered.putAll(byPriority);
        return ordered.entrySet().stream()
                .map(goal -> goal.getKey().name() + " " + goal.getValue().toMinutes() + " 分")
                .collect(Collectors.joining(" / "));
    }
}
