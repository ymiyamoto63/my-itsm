package com.example.backend.servicedesk.slagoal.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.application.ProjectAdministration;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.RequestType;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.platform.workflow.domain.ProjectProcessChanged;
import com.example.backend.servicedesk.request.application.ProjectSlaGoals;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class SlaGoalBook {

    private final ProjectAdministration projects;
    private final ProjectSlaGoals goals;
    private final ApplicationEventPublisher events;

    public SlaGoalBook(ProjectAdministration projects, ProjectSlaGoals goals, ApplicationEventPublisher events) {
        this.projects = projects;
        this.goals = goals;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public SlaGoals goals(ProjectKey key) {
        return goals.find(projects.getProject(key).id());
    }

    @Transactional
    public SlaGoals updateGoals(ProjectKey key, SlaGoals updated, User actor) {
        ProjectId project = projects.getProject(key).id();
        SlaGoals before = goals.find(project);
        goals.save(project, updated);
        record(actor, key, null, before, updated);
        return updated;
    }

    @Transactional(readOnly = true)
    public SlaGoals typeGoals(ProjectKey key, RequestTypeId type) {
        return goals.findForType(projects.getRequestType(key, type).id());
    }

    @Transactional
    public SlaGoals updateTypeGoals(ProjectKey key, RequestTypeId type, SlaGoals updated, User actor) {
        RequestType requestType = projects.getRequestType(key, type);
        SlaGoals before = goals.findForType(requestType.id());
        goals.saveForType(requestType.id(), updated);
        record(actor, key, requestType.name(), before, updated);
        return updated;
    }

    private void record(User actor, ProjectKey key, @Nullable String requestType, SlaGoals before, SlaGoals after) {
        List<SettingChange> changes = GoalChanges.between(before, after);
        if (!changes.isEmpty()) {
            events.publishEvent(
                    new ProjectProcessChanged(actor, key, requestType, ProjectProcessChanged.Part.SLA_GOALS, changes));
        }
    }
}
