package com.example.backend.integration.automation.application;

import com.example.backend.integration.automation.domain.AutomationRule;
import com.example.backend.integration.automation.domain.AutomationRuleChanged;
import com.example.backend.integration.automation.domain.RuleAction;
import com.example.backend.integration.automation.domain.RuleDraft;
import com.example.backend.integration.automation.domain.RuleId;
import com.example.backend.integration.automation.domain.RuleRun;
import com.example.backend.platform.identity.application.StaffDirectory;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.project.application.AgentScope;
import com.example.backend.platform.project.application.ProjectAdministration;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.RequestType;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.platform.team.application.TeamDirectory;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.workflow.application.Workflows;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.ChangeKind;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class RuleAdministration {

    private final ProjectAdministration projects;
    private final Workflows workflows;
    private final StaffDirectory staff;
    private final TeamDirectory teams;
    private final AgentScope scope;
    private final AutomationRules rules;
    private final ApplicationEventPublisher events;

    public RuleAdministration(
            ProjectAdministration projects,
            Workflows workflows,
            StaffDirectory staff,
            TeamDirectory teams,
            AgentScope scope,
            AutomationRules rules,
            ApplicationEventPublisher events) {
        this.projects = projects;
        this.workflows = workflows;
        this.staff = staff;
        this.teams = teams;
        this.scope = scope;
        this.rules = rules;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<AutomationRule> list(ProjectKey key) {
        return rules.findByProject(projectId(key));
    }

    @Transactional
    public AutomationRule create(ProjectKey key, RuleDraft draft, User actor) {
        check(key, draft);
        AutomationRule created = rules.insert(projectId(key), draft);
        events.publishEvent(new AutomationRuleChanged(actor, key, created.name(), ChangeKind.CREATED, List.of()));
        return created;
    }

    @Transactional
    public AutomationRule update(ProjectKey key, RuleId id, RuleDraft draft, User actor) {
        check(key, draft);
        AutomationRule before = get(key, id);
        AutomationRule after = rules.update(projectId(key), id, draft).orElseThrow();
        if (!before.equals(after)) {
            events.publishEvent(new AutomationRuleChanged(
                    actor,
                    key,
                    after.name(),
                    ChangeKind.CHANGED,
                    SettingChange.differences(
                            new SettingChange("name", before.name(), after.name()),
                            new SettingChange(
                                    "enabled", String.valueOf(before.enabled()), String.valueOf(after.enabled())),
                            new SettingChange(
                                    "trigger",
                                    before.trigger().name(),
                                    after.trigger().name()))));
        }
        return after;
    }

    @Transactional
    public void delete(ProjectKey key, RuleId id, User actor) {
        AutomationRule rule = get(key, id);
        rules.delete(projectId(key), id);
        events.publishEvent(new AutomationRuleChanged(actor, key, rule.name(), ChangeKind.DELETED, List.of()));
    }

    private AutomationRule get(ProjectKey key, RuleId id) {
        return rules.find(projectId(key), id).orElseThrow(() -> notFound(id));
    }

    @Transactional(readOnly = true)
    public List<RuleRun> runs(ProjectKey key, RuleId id) {
        return rules.recentRuns(get(key, id).id());
    }

    private void check(ProjectKey key, RuleDraft draft) {
        Set<StatusId> named = new HashSet<>(draft.conditions().statuses());
        for (RuleAction action : draft.actions()) {
            switch (action) {
                case RuleAction.MoveTo(StatusId to) -> named.add(to);
                case RuleAction.Assign(UserId assignee)
                when assignee != null -> {
                    User member = staff.findStaff(assignee)
                            .orElseThrow(() -> new InvalidInputException("only agents and admins can be assigned"));
                    if (!scope.handles(member, key)) {
                        throw new InvalidInputException(member.displayName() + " does not handle " + key.value());
                    }
                }
                case RuleAction.HandOver(TeamId team) -> {
                    var _ = teams.inProject(key, team);
                }
                default -> {}
            }
        }
        Set<StatusId> statuses =
                workflows.get(key).statuses().stream().map(WorkflowStatus::id).collect(Collectors.toSet());
        if (!statuses.containsAll(named)) {
            throw new InvalidInputException("a rule may name only statuses of the project's workflow");
        }
        Set<RequestTypeId> requestTypes =
                projects.listRequestTypes(key).stream().map(RequestType::id).collect(Collectors.toSet());
        if (!requestTypes.containsAll(draft.conditions().requestTypes())) {
            throw new InvalidInputException("a rule may name only request types of the project");
        }
    }

    private ProjectId projectId(ProjectKey key) {
        return projects.getProject(key).id();
    }

    private static NotFoundException notFound(RuleId id) {
        return new NotFoundException("no automation rule " + id.value());
    }
}
