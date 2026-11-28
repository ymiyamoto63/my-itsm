package com.example.backend.automation.application;

import com.example.backend.automation.domain.AutomationRule;
import com.example.backend.automation.domain.RuleAction;
import com.example.backend.automation.domain.RuleRun;
import com.example.backend.automation.domain.Trigger;
import com.example.backend.request.application.RequestChanges;
import com.example.backend.request.domain.ActivityRecorded;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.RequestSubmitted;
import com.example.backend.request.domain.ServiceRequest;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Component
class RuleEngine {

    private final AutomationRules rules;
    private final RequestChanges changes;
    private final TransactionTemplate separately;

    RuleEngine(AutomationRules rules, RequestChanges changes, PlatformTransactionManager transactions) {
        this.rules = rules;
        this.changes = changes;
        this.separately = new TransactionTemplate(
                transactions, new DefaultTransactionDefinition(TransactionDefinition.PROPAGATION_REQUIRES_NEW));
    }

    @TransactionalEventListener
    void submitted(RequestSubmitted event) {
        run(event.request().key(), Trigger.REQUEST_CREATED);
    }

    @TransactionalEventListener
    void recorded(ActivityRecorded event) {
        Trigger.of(event.activity(), event.request().reporter())
                .ifPresent(trigger -> run(event.request().key(), trigger));
    }

    private void run(RequestKey key, Trigger trigger) {
        List<AutomationRule> candidates =
                Objects.requireNonNull(separately.execute(status -> rules.findEnabled(key.project(), trigger)));
        for (AutomationRule rule : candidates) {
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
                case RuleAction.Comment(var body, var internal) -> changes.comment(key, actor, body, internal);
            }
        }
        rules.recordRun(rule.id(), request.id(), RuleRun.Outcome.SUCCEEDED, "");
    }
}
