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
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.team.application.TeamDirectory;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.workflow.application.Workflows;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ChangeKind;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.net.URI;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class RuleAdministration {

    private final ItServiceAdministration itServices;
    private final Workflows workflows;
    private final StaffDirectory staff;
    private final TeamDirectory teams;
    private final AgentScope scope;
    private final AutomationRules rules;
    private final ApplicationEventPublisher events;
    private final ItServiceStewards stewards;
    private final Webhooks webhooks;

    public RuleAdministration(
            ItServiceAdministration itServices,
            Workflows workflows,
            StaffDirectory staff,
            TeamDirectory teams,
            AgentScope scope,
            AutomationRules rules,
            ApplicationEventPublisher events,
            ItServiceStewards stewards,
            Webhooks webhooks) {
        this.stewards = stewards;
        this.webhooks = webhooks;
        this.itServices = itServices;
        this.workflows = workflows;
        this.staff = staff;
        this.teams = teams;
        this.scope = scope;
        this.rules = rules;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<AutomationRule> list(ItServiceKey key) {
        return rules.findByItService(itServiceId(key));
    }

    @Transactional
    public AutomationRule create(ItServiceKey key, RuleDraft draft, User actor) {
        stewards.check(actor, key);
        check(key, draft);
        AutomationRule created = rules.insert(itServiceId(key), draft);
        events.publishEvent(new AutomationRuleChanged(actor, key, created.name(), ChangeKind.CREATED, List.of()));
        return created;
    }

    @Transactional
    public AutomationRule update(ItServiceKey key, RuleId id, RuleDraft draft, User actor) {
        stewards.check(actor, key);
        check(key, draft);
        AutomationRule before = get(key, id);
        AutomationRule after = rules.update(itServiceId(key), id, draft).orElseThrow();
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
    public void delete(ItServiceKey key, RuleId id, User actor) {
        stewards.check(actor, key);
        AutomationRule rule = get(key, id);
        rules.delete(itServiceId(key), id);
        events.publishEvent(new AutomationRuleChanged(actor, key, rule.name(), ChangeKind.DELETED, List.of()));
    }

    private AutomationRule get(ItServiceKey key, RuleId id) {
        return rules.find(itServiceId(key), id).orElseThrow(() -> notFound(id));
    }

    @Transactional(readOnly = true)
    public List<RuleRun> runs(ItServiceKey key, RuleId id) {
        return rules.recentRuns(get(key, id).id());
    }

    private void check(ItServiceKey key, RuleDraft draft) {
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
                    var _ = teams.inItService(key, team);
                }
                case RuleAction.CallWebhook(URI url) -> requireAccepted(url);
                case RuleAction.PostToChat(var _, URI url, var _) -> requireAccepted(url);
                default -> {}
            }
        }
        Set<StatusId> statuses =
                workflows.get(key).statuses().stream().map(WorkflowStatus::id).collect(Collectors.toSet());
        if (!statuses.containsAll(named)) {
            throw new InvalidInputException("a rule may name only statuses of the itService's workflow");
        }
        Set<RequestTypeId> requestTypes =
                itServices.listRequestTypes(key).stream().map(RequestType::id).collect(Collectors.toSet());
        if (!requestTypes.containsAll(draft.conditions().requestTypes())) {
            throw new InvalidInputException("a rule may name only request types of the itService");
        }
    }

    private void requireAccepted(URI url) {
        if (!webhooks.accepts(url)) {
            throw new InvalidInputException("a webhook needs an https URL: " + url);
        }
    }

    private ItServiceId itServiceId(ItServiceKey key) {
        return itServices.getItService(key).id();
    }

    private static NotFoundException notFound(RuleId id) {
        return new NotFoundException("no automation rule " + id.value());
    }
}
