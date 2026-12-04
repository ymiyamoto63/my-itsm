package com.example.backend.integration.automation.application;

import com.example.backend.integration.automation.domain.AutomationRule;
import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.application.SlaMeter;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.slametric.application.CustomSlaMeter;
import com.example.backend.servicedesk.slametric.domain.CustomSlaClock;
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
    private final CustomSlaMeter customSla;

    RuleClock(
            AutomationRules rules, RuleRunner runner, RequestChanges changes, SlaMeter sla, CustomSlaMeter customSla) {
        this.rules = rules;
        this.runner = runner;
        this.changes = changes;
        this.sla = sla;
        this.customSla = customSla;
    }

    @Scheduled(cron = "${app.automation.schedule}")
    public void tick() {
        runDueRules();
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
        return runner.read(() -> {
            List<ServiceRequest> requests =
                    rules.unhandledOpenRequests(rule).stream().map(changes::get).toList();
            Map<RequestKey, List<SlaClock>> clocks = sla.measure(requests);
            Map<RequestKey, List<CustomSlaClock>> customClocks = customSla.measure(requests);
            return requests.stream()
                    .map(ServiceRequest::key)
                    .filter(key -> rule.isDueFor(
                            clocks.getOrDefault(key, List.of()), customClocks.getOrDefault(key, List.of())))
                    .toList();
        });
    }
}
