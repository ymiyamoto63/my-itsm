package com.example.backend.workflow.application;

import com.example.backend.identity.domain.User;
import com.example.backend.project.application.ProjectAdministration;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.SettingChange;
import com.example.backend.workflow.domain.ProjectProcessChanged;
import com.example.backend.workflow.domain.Workflow;
import com.example.backend.workflow.domain.WorkflowDraft;
import com.example.backend.workflow.domain.WorkflowStatus;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class Workflows {

    private final ProjectAdministration projects;
    private final ProjectWorkflows workflows;
    private final ApplicationEventPublisher events;

    public Workflows(ProjectAdministration projects, ProjectWorkflows workflows, ApplicationEventPublisher events) {
        this.projects = projects;
        this.workflows = workflows;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Workflow get(ProjectKey key) {
        return workflows.find(projects.getProject(key).key());
    }

    @Transactional
    public Workflow update(ProjectKey key, WorkflowDraft draft, User actor) {
        Workflow before = get(key);
        workflows.save(projects.getProject(key).id(), draft);
        Workflow after = workflows.find(key);
        if (!before.equals(after)) {
            events.publishEvent(new ProjectProcessChanged(
                    actor,
                    key,
                    null,
                    ProjectProcessChanged.Part.WORKFLOW,
                    SettingChange.differences(new SettingChange("statuses", statusNames(before), statusNames(after)))));
        }
        return after;
    }

    private static String statusNames(Workflow workflow) {
        return workflow.statuses().stream().map(WorkflowStatus::name).collect(Collectors.joining(", "));
    }
}
