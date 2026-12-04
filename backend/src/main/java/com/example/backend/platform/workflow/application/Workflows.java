package com.example.backend.platform.workflow.application;

import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.application.ProjectAdministration;
import com.example.backend.platform.project.application.ProjectReach;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.workflow.domain.ProjectProcessChanged;
import com.example.backend.platform.workflow.domain.Workflow;
import com.example.backend.platform.workflow.domain.WorkflowDraft;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.SettingChange;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class Workflows {

    private final ProjectAdministration projects;
    private final ProjectWorkflows workflows;
    private final Users users;
    private final ProjectReach reach;
    private final ApplicationEventPublisher events;

    public Workflows(
            ProjectAdministration projects,
            ProjectWorkflows workflows,
            Users users,
            ProjectReach reach,
            ApplicationEventPublisher events) {
        this.projects = projects;
        this.workflows = workflows;
        this.users = users;
        this.reach = reach;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Workflow get(ProjectKey key) {
        return workflows.find(projects.getProject(key).key());
    }

    @Transactional
    public Workflow update(ProjectKey key, WorkflowDraft draft, User actor) {
        Workflow before = get(key);
        checkApprovers(key, draft);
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

    private void checkApprovers(ProjectKey key, WorkflowDraft draft) {
        draft.statuses().stream()
                .map(WorkflowDraft.StatusDraft::approval)
                .filter(Objects::nonNull)
                .flatMap(approval -> approval.approvers().stream())
                .map(users::findAccountByEmail)
                .flatMap(Optional::stream)
                .map(UserAccount::user)
                .filter(approver -> !reach.admits(approver, key))
                .findFirst()
                .ifPresent(approver -> {
                    throw new InvalidInputException(approver.displayName() + " does not handle " + key.value());
                });
    }

    private static String statusNames(Workflow workflow) {
        return workflow.statuses().stream().map(WorkflowStatus::name).collect(Collectors.joining(", "));
    }
}
