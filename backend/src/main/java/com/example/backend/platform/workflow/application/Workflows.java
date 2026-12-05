package com.example.backend.platform.workflow.application;

import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.SupportDeskAdministration;
import com.example.backend.platform.supportdesk.application.SupportDeskReach;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.workflow.domain.SupportDeskProcessChanged;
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

    private final SupportDeskAdministration supportDesks;
    private final SupportDeskWorkflows workflows;
    private final Users users;
    private final SupportDeskReach reach;
    private final ApplicationEventPublisher events;

    public Workflows(
            SupportDeskAdministration supportDesks,
            SupportDeskWorkflows workflows,
            Users users,
            SupportDeskReach reach,
            ApplicationEventPublisher events) {
        this.supportDesks = supportDesks;
        this.workflows = workflows;
        this.users = users;
        this.reach = reach;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Workflow get(SupportDeskKey key) {
        return workflows.find(supportDesks.getSupportDesk(key).key());
    }

    @Transactional
    public Workflow update(SupportDeskKey key, WorkflowDraft draft, User actor) {
        Workflow before = get(key);
        checkApprovers(key, draft);
        workflows.save(supportDesks.getSupportDesk(key).id(), draft);
        Workflow after = workflows.find(key);
        if (!before.equals(after)) {
            events.publishEvent(new SupportDeskProcessChanged(
                    actor,
                    key,
                    null,
                    SupportDeskProcessChanged.Part.WORKFLOW,
                    SettingChange.differences(new SettingChange("statuses", statusNames(before), statusNames(after)))));
        }
        return after;
    }

    private void checkApprovers(SupportDeskKey key, WorkflowDraft draft) {
        draft.statuses().stream()
                .map(WorkflowDraft.StatusDraft::approval)
                .filter(Objects::nonNull)
                .flatMap(approval -> approval.approvers().stream())
                .map(users::findAccountByEmail)
                .flatMap(Optional::stream)
                .map(UserAccount::user)
                .filter(approver -> !reach.mayApprove(approver, key))
                .findFirst()
                .ifPresent(approver -> {
                    throw new InvalidInputException(approver.displayName() + " cannot approve in " + key.value());
                });
    }

    private static String statusNames(Workflow workflow) {
        return workflow.statuses().stream().map(WorkflowStatus::name).collect(Collectors.joining(", "));
    }
}
