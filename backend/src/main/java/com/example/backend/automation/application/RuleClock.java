package com.example.backend.automation.application;

import com.example.backend.automation.domain.AutomationRule;
import com.example.backend.automation.domain.Trigger;
import com.example.backend.request.application.RequestChanges;
import com.example.backend.request.application.SlaMeter;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.SlaClock;
import com.example.backend.tenant.application.TenantJobs;
import java.util.List;
import java.util.Map;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RuleClock {

    private final AutomationRules rules;
    private final RuleRunner runner;
    private final RequestChanges changes;
    private final SlaMeter sla;
    private final TenantJobs jobs;

    RuleClock(AutomationRules rules, RuleRunner runner, RequestChanges changes, SlaMeter sla, TenantJobs jobs) {
        this.rules = rules;
        this.runner = runner;
        this.changes = changes;
        this.sla = sla;
        this.jobs = jobs;
    }

    @Scheduled(cron = "${app.automation.schedule}")
    public void tick() {
        jobs.forEachTenant(this::runDueRules);
    }

    private void runDueRules() {
        for (AutomationRule rule : runner.read(rules::findEnabledTimed)) {
            for (RequestKey key : due(rule)) {
                runner.run(rule, key, rule.trigger());
            }
        }
    }

    private List<RequestKey> due(AutomationRule rule) {
        if (rule.trigger() == Trigger.REQUEST_IDLE) {
            return runner.read(() -> rules.idleRequests(rule));
        }
        Map<RequestKey, List<SlaClock>> clocks = runner.read(() -> sla.measure(
                rules.unhandledOpenRequests(rule).stream().map(changes::get).toList()));
        return clocks.entrySet().stream()
                .filter(entry -> rule.isDueFor(entry.getValue()))
                .map(Map.Entry::getKey)
                .toList();
    }
}
