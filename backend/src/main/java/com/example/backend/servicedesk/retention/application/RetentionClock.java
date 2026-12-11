package com.example.backend.servicedesk.retention.application;

import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.retention.domain.DataPurged;
import com.example.backend.servicedesk.retention.domain.PurgeCutoffs;
import com.example.backend.servicedesk.servicefile.application.ServiceFiles;
import java.time.Clock;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class RetentionClock {

    private final RetentionPolicies policies;
    private final Purges purges;
    private final ServiceFiles serviceFiles;
    private final Users users;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transactions;
    private final Clock clock;

    RetentionClock(
            RetentionPolicies policies,
            Purges purges,
            ServiceFiles serviceFiles,
            Users users,
            ApplicationEventPublisher events,
            TransactionTemplate transactions,
            Clock clock) {
        this.policies = policies;
        this.purges = purges;
        this.serviceFiles = serviceFiles;
        this.users = users;
        this.events = events;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.retention.schedule}")
    public void tick() {
        transactions.executeWithoutResult(status -> policies.find().ifPresent(this::purge));
    }

    private void purge(AppliedPolicy applied) {
        PurgeCutoffs cutoffs = applied.policy()
                .cutoffs(clock.instant(), BusinessCalendar.standard().zone());
        List<RequestKey> requests = purges.deleteRequests(cutoffs.requestsDoneBefore());
        int attachments = purges.deleteAttachments(cutoffs.attachmentsUploadedBefore());
        int files = serviceFiles.deleteExpiredBefore(cutoffs.serviceFilesExpiredBefore());
        if (requests.isEmpty() && attachments == 0 && files == 0) {
            return;
        }
        users.findById(applied.setBy())
                .ifPresent(actor -> events.publishEvent(new DataPurged(actor, requests, attachments, files)));
    }
}
