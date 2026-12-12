package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.Alert;
import com.example.backend.alerting.alert.domain.AlertEscalated;
import com.example.backend.alerting.alert.domain.DueEscalation;
import com.example.backend.alerting.alert.domain.EscalationStep;
import com.example.backend.alerting.oncall.application.OnCallSchedules;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class EscalationClock {

    private final Alerts alerts;
    private final OnCallSchedules onCall;
    private final Recipients recipients;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transactions;
    private final Clock clock;

    EscalationClock(
            Alerts alerts,
            OnCallSchedules onCall,
            Recipients recipients,
            ApplicationEventPublisher events,
            TransactionTemplate transactions,
            Clock clock) {
        this.clock = clock;
        this.alerts = alerts;
        this.onCall = onCall;
        this.recipients = recipients;
        this.events = events;
        this.transactions = transactions;
    }

    @Scheduled(cron = "${app.alert.escalation-schedule}", zone = "Asia/Tokyo")
    public void tick() {
        transactions.executeWithoutResult(status -> escalateDue());
    }

    private void escalateDue() {
        for (DueEscalation due : alerts.claimDueEscalations(clock.instant())) {
            Alert alert = alerts.find(due.alert()).orElseThrow();
            events.publishEvent(new AlertEscalated(alert, due.step(), recipientsOf(due.step(), due.itService())));
        }
    }

    private List<UserId> recipientsOf(EscalationStep step, ItServiceKey itService) {
        return switch (step.target()) {
            case NEXT_ON_CALL ->
                recipients.active(onCall.onCallNext(itService)).stream().toList();
            case ADMINS -> recipients.admins();
            case USER ->
                recipients.active(Optional.ofNullable(step.user())).stream().toList();
        };
    }
}
