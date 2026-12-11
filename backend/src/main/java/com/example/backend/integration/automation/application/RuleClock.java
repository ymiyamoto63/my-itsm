package com.example.backend.integration.automation.application;

import com.example.backend.integration.automation.domain.AutomationRule;
import com.example.backend.integration.automation.domain.Delay;
import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.itservice.application.BusinessCalendars;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.application.SlaClocks;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.SlaClock;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RuleClock {

    private final AutomationRules rules;
    private final RuleRunner runner;
    private final RequestChanges changes;
    private final SlaClocks sla;
    private final BusinessCalendars calendars;
    private final Clock clock;

    RuleClock(
            AutomationRules rules,
            RuleRunner runner,
            RequestChanges changes,
            SlaClocks sla,
            BusinessCalendars calendars,
            Clock clock) {
        this.rules = rules;
        this.runner = runner;
        this.changes = changes;
        this.sla = sla;
        this.calendars = calendars;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.automation.schedule}", zone = "Asia/Tokyo")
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

    private List<RequestKey> waitedLongEnough(AutomationRule rule) {
        Delay delay = Objects.requireNonNull(rule.delay());
        Instant now = clock.instant();
        Map<ItServiceId, BusinessCalendar> calendarOf = new HashMap<>();
        return rules.waitingRequests(rule).stream()
                .filter(request -> delay.isOver(
                        request.since(), now, calendarOf.computeIfAbsent(request.itService(), calendars::find)))
                .map(WaitingRequest::key)
                .toList();
    }

    private List<RequestKey> due(AutomationRule rule) {
        if (rule.trigger() != Trigger.SLA_NEARLY_BREACHED) {
            return runner.read(() -> waitedLongEnough(rule));
        }
        return runner.read(() -> {
            List<ServiceRequest> requests =
                    rules.unhandledOpenRequests(rule).stream().map(changes::get).toList();
            Map<RequestKey, List<SlaClock>> clocks = sla.measure(requests);
            return requests.stream()
                    .map(ServiceRequest::key)
                    .filter(key -> rule.isDueFor(clocks.getOrDefault(key, List.of())))
                    .toList();
        });
    }
}
