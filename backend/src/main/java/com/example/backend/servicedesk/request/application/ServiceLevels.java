package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.application.AgentScope;
import com.example.backend.platform.project.application.ProjectAdministration;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.RequestType;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.platform.workflow.domain.ProjectProcessChanged;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import com.example.backend.servicedesk.request.domain.SlaMetric;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.SettingChange;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServiceLevels {

    public static final int MAX_REQUESTS = 200;

    private final ProjectAdministration projects;
    private final ProjectSlaGoals goals;
    private final ServiceRequests requests;
    private final SlaMeter meter;
    private final AgentScope scope;
    private final ApplicationEventPublisher events;

    public ServiceLevels(
            ProjectAdministration projects,
            ProjectSlaGoals goals,
            ServiceRequests requests,
            SlaMeter meter,
            AgentScope scope,
            ApplicationEventPublisher events) {
        this.projects = projects;
        this.goals = goals;
        this.requests = requests;
        this.meter = meter;
        this.scope = scope;
        this.events = events;
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public Map<RequestKey, List<SlaClock>> measure(User viewer, List<RequestKey> keys) {
        if (keys.size() > MAX_REQUESTS) {
            throw new InvalidInputException("SLAs can be measured for at most " + MAX_REQUESTS + " requests at once");
        }
        Set<ProjectKey> closed = scope.closedTo(viewer);
        return meter.measure(requests.findByKeys(keys).stream()
                .filter(request -> !closed.contains(request.key().project()))
                .toList());
    }

    @AdminOnly
    @Transactional(readOnly = true)
    public SlaGoals goals(ProjectKey key) {
        return goals.find(projects.getProject(key).id());
    }

    @AdminOnly
    @Transactional
    public SlaGoals updateGoals(ProjectKey key, SlaGoals updated, User actor) {
        ProjectId project = projects.getProject(key).id();
        SlaGoals before = goals.find(project);
        goals.save(project, updated);
        record(actor, key, null, before, updated);
        return updated;
    }

    @AdminOnly
    @Transactional(readOnly = true)
    public SlaGoals typeGoals(ProjectKey key, RequestTypeId type) {
        return goals.findForType(projects.getRequestType(key, type).id());
    }

    @AdminOnly
    @Transactional
    public SlaGoals updateTypeGoals(ProjectKey key, RequestTypeId type, SlaGoals updated, User actor) {
        RequestType requestType = projects.getRequestType(key, type);
        SlaGoals before = goals.findForType(requestType.id());
        goals.saveForType(requestType.id(), updated);
        record(actor, key, requestType.name(), before, updated);
        return updated;
    }

    private void record(User actor, ProjectKey key, @Nullable String requestType, SlaGoals before, SlaGoals after) {
        Map<String, String> targetsBefore = targets(before);
        Map<String, String> targetsAfter = targets(after);
        List<SettingChange> changes = Arrays.stream(SlaMetric.values())
                .flatMap(metric -> Arrays.stream(Priority.values()).map(priority -> goalName(metric, priority)))
                .map(goal -> new SettingChange(
                        goal, targetsBefore.getOrDefault(goal, ""), targetsAfter.getOrDefault(goal, "")))
                .filter(change -> !change.before().equals(change.after()))
                .toList();
        if (!changes.isEmpty()) {
            events.publishEvent(
                    new ProjectProcessChanged(actor, key, requestType, ProjectProcessChanged.Part.SLA_GOALS, changes));
        }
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
