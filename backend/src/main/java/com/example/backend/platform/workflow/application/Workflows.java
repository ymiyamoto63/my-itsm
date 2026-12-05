package com.example.backend.platform.workflow.application;

import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.workflow.domain.ItServiceProcessChanged;
import com.example.backend.platform.workflow.domain.Workflow;
import com.example.backend.platform.workflow.domain.WorkflowDraft;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.SettingChange;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class Workflows {

    private final ItServiceAdministration itServices;
    private final ItServiceWorkflows workflows;
    private final Users users;
    private final ItServiceReach reach;
    private final ApplicationEventPublisher events;
    private final ItServiceStewards stewards;

    public Workflows(
            ItServiceAdministration itServices,
            ItServiceWorkflows workflows,
            Users users,
            ItServiceReach reach,
            ApplicationEventPublisher events,
            ItServiceStewards stewards) {
        this.stewards = stewards;
        this.itServices = itServices;
        this.workflows = workflows;
        this.users = users;
        this.reach = reach;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Workflow get(ItServiceKey key) {
        return workflows.find(itServices.getItService(key).key());
    }

    @Transactional
    public Workflow update(ItServiceKey key, WorkflowDraft draft, User actor) {
        stewards.check(actor, key);
        Workflow before = get(key);
        checkApprovers(key, draft);
        workflows.save(itServices.getItService(key).id(), draft);
        Workflow after = workflows.find(key);
        if (!before.equals(after)) {
            events.publishEvent(new ItServiceProcessChanged(
                    actor,
                    key,
                    null,
                    ItServiceProcessChanged.Part.WORKFLOW,
                    SettingChange.differences(new SettingChange("statuses", statusNames(before), statusNames(after)))));
        }
        return after;
    }

    private void checkApprovers(ItServiceKey key, WorkflowDraft draft) {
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
