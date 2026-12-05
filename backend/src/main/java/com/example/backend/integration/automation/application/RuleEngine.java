package com.example.backend.integration.automation.application;

import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.servicedesk.request.domain.ActivityRecorded;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.RequestSubmitted;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class RuleEngine {

    private final AutomationRules rules;
    private final RuleRunner runner;

    RuleEngine(AutomationRules rules, RuleRunner runner) {
        this.rules = rules;
        this.runner = runner;
    }

    @TransactionalEventListener
    void submitted(RequestSubmitted event) {
        run(event.request().key(), Trigger.REQUEST_CREATED);
    }

    @TransactionalEventListener
    void recorded(ActivityRecorded event) {
        Trigger.of(event.activity(), event.request().reporter())
                .forEach(trigger -> run(event.request().key(), trigger));
    }

    private void run(RequestKey key, Trigger trigger) {
        runner.runAll(runner.read(() -> rules.findEnabled(key.supportDesk(), trigger)), key, trigger);
    }
}
