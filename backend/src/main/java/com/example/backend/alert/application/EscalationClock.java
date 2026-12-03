package com.example.backend.alert.application;

import com.example.backend.alert.domain.Alert;
import com.example.backend.alert.domain.AlertEscalated;
import com.example.backend.alert.domain.DueEscalation;
import com.example.backend.alert.domain.EscalationStep;
import com.example.backend.identity.domain.UserId;
import com.example.backend.oncall.application.OnCallSchedules;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.tenant.application.TenantJobs;
import java.time.Instant;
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
    private final TenantJobs jobs;
    private final TransactionTemplate transactions;

    EscalationClock(
            Alerts alerts,
            OnCallSchedules onCall,
            Recipients recipients,
            ApplicationEventPublisher events,
            TenantJobs jobs,
            TransactionTemplate transactions) {
        this.alerts = alerts;
        this.onCall = onCall;
        this.recipients = recipients;
        this.events = events;
        this.jobs = jobs;
        this.transactions = transactions;
    }

    @Scheduled(cron = "${app.alert.escalation-schedule}")
    public void tick() {
        jobs.forEachTenant(() -> transactions.executeWithoutResult(status -> escalateDue()));
    }

    private void escalateDue() {
        for (DueEscalation due : alerts.claimDueEscalations(Instant.now())) {
            Alert alert = alerts.find(due.alert()).orElseThrow();
            events.publishEvent(new AlertEscalated(alert, due.step(), recipientsOf(due.step(), due.project())));
        }
    }

    private List<UserId> recipientsOf(EscalationStep step, ProjectKey project) {
        return switch (step.target()) {
            case NEXT_ON_CALL ->
                recipients.active(onCall.onCallNext(project)).stream().toList();
            case ADMINS -> recipients.admins();
            case USER ->
                recipients.active(Optional.ofNullable(step.user())).stream().toList();
        };
    }
}
