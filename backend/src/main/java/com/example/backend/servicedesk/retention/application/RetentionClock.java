package com.example.backend.servicedesk.retention.application;

import com.example.backend.configuration.asset.application.Assets;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.retention.domain.DataPurged;
import com.example.backend.servicedesk.retention.domain.EndedCompanyPurge;
import com.example.backend.servicedesk.retention.domain.PurgeCutoffs;
import com.example.backend.servicedesk.servicefile.application.ServiceFiles;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class RetentionClock {

    private final RetentionPolicies policies;
    private final Purges purges;
    private final EndedCompanies endedCompanies;
    private final Assets assets;
    private final ServiceFiles serviceFiles;
    private final Users users;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transactions;
    private final Clock clock;

    RetentionClock(
            RetentionPolicies policies,
            Purges purges,
            EndedCompanies endedCompanies,
            Assets assets,
            ServiceFiles serviceFiles,
            Users users,
            ApplicationEventPublisher events,
            TransactionTemplate transactions,
            Clock clock) {
        this.policies = policies;
        this.purges = purges;
        this.endedCompanies = endedCompanies;
        this.assets = assets;
        this.serviceFiles = serviceFiles;
        this.users = users;
        this.events = events;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.retention.schedule}", zone = "Asia/Tokyo")
    public void tick() {
        transactions.executeWithoutResult(status -> policies.find().ifPresent(this::purge));
    }

    private void purge(AppliedPolicy applied) {
        Instant now = clock.instant();
        PurgeCutoffs cutoffs =
                applied.policy().cutoffs(now, BusinessCalendar.standard().zone());
        List<EndedCompanyPurge> companies = endedCompanies.due(cutoffs.contractsEndedBefore()).stream()
                .map(company -> new EndedCompanyPurge(
                        company.getValue(),
                        purges.deleteRequestsOf(company.getKey()),
                        assets.deleteHeldByCompany(company.getKey()),
                        purges.anonymizeCustomersOf(company.getKey(), now)))
                .filter(EndedCompanyPurge::removedAnything)
                .toList();
        List<RequestKey> requests = new ArrayList<>(purges.deleteRequests(cutoffs.requestsDoneBefore()));
        companies.forEach(company -> requests.addAll(company.requests()));
        int attachments = purges.deleteAttachments(cutoffs.attachmentsUploadedBefore());
        int files = serviceFiles.deleteExpiredBefore(cutoffs.serviceFilesExpiredBefore());
        if (requests.isEmpty() && attachments == 0 && files == 0 && companies.isEmpty()) {
            return;
        }
        users.findById(applied.setBy())
                .ifPresent(actor -> events.publishEvent(new DataPurged(
                        actor,
                        requests,
                        attachments,
                        files,
                        companies.stream().map(EndedCompanyPurge::company).toList(),
                        companies.stream().mapToInt(EndedCompanyPurge::assets).sum(),
                        companies.stream()
                                .mapToInt(EndedCompanyPurge::anonymizedCustomers)
                                .sum())));
    }
}
