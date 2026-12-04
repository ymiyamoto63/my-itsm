package com.example.backend.integration.automation.application;

import com.example.backend.integration.automation.domain.AutomationRule;
import com.example.backend.integration.automation.domain.RuleAction;
import com.example.backend.integration.automation.domain.RuleRun;
import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Component
class RuleRunner {

    private final AutomationRules rules;
    private final RequestChanges changes;
    private final RuleMessenger messenger;
    private final TransactionTemplate separately;

    RuleRunner(
            AutomationRules rules,
            RequestChanges changes,
            RuleMessenger messenger,
            PlatformTransactionManager transactions) {
        this.rules = rules;
        this.changes = changes;
        this.messenger = messenger;
        this.separately = new TransactionTemplate(
                transactions, new DefaultTransactionDefinition(TransactionDefinition.PROPAGATION_REQUIRES_NEW));
    }

    <T> T read(Supplier<T> query) {
        return Objects.requireNonNull(separately.execute(status -> query.get()));
    }

    void runAll(List<AutomationRule> candidates, RequestKey key, Trigger trigger) {
        for (AutomationRule rule : candidates) {
            run(rule, key, trigger);
        }
    }

    void run(AutomationRule rule, RequestKey key, Trigger trigger) {
        try {
            separately.executeWithoutResult(status -> apply(rule, key, trigger));
        } catch (RuntimeException failure) {
            separately.executeWithoutResult(status -> rules.recordRun(
                    rule.id(),
                    changes.get(key).id(),
                    RuleRun.Outcome.FAILED,
                    Objects.requireNonNullElse(
                            failure.getMessage(), failure.getClass().getSimpleName())));
        }
    }

    private void apply(AutomationRule rule, RequestKey key, Trigger trigger) {
        ServiceRequest request = changes.get(key);
        if (!rule.firesOn(trigger, request)) {
            return;
        }
        Actor actor = new Actor.Rule(rule.name());
        for (RuleAction action : rule.actions()) {
            switch (action) {
                case RuleAction.Assign(var assignee) -> changes.assign(key, actor, assignee);
                case RuleAction.SetPriority(var priority) -> changes.changePriority(key, actor, priority);
                case RuleAction.MoveTo(var status) -> {
                    if (!changes.get(key).status().id().equals(status)) {
                        changes.moveTo(key, actor, status);
                    }
                }
                case RuleAction.AddLabel(var label) ->
                    changes.changeLabels(key, actor, changes.get(key).labels().with(label));
                case RuleAction.RemoveLabel(var label) ->
                    changes.changeLabels(key, actor, changes.get(key).labels().without(label));
                case RuleAction.HandOver(var team) -> changes.assignTeam(key, actor, team);
                case RuleAction.Comment(var body, var internal) ->
                    changes.comment(key, actor, new ActivityChange.Commented(body, internal));
                case RuleAction.Notify notify -> messenger.notify(changes.get(key), notify);
                case RuleAction.CallWebhook webhook -> messenger.call(rule, trigger, changes.get(key), webhook);
                case RuleAction.PostToChat chat -> messenger.chat(rule, trigger, changes.get(key), chat);
            }
        }
        rules.recordRun(rule.id(), request.id(), RuleRun.Outcome.SUCCEEDED, "");
    }
}
