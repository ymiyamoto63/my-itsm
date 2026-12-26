package com.example.backend.servicedesk.retention.application;

import com.example.backend.configuration.asset.application.Assets;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.retention.domain.DataPurged;
import com.example.backend.servicedesk.retention.domain.EndedCompanyPurge;
import com.example.backend.servicedesk.retention.domain.PurgeCutoffs;
import com.example.backend.servicedesk.servicefile.application.ServiceFiles;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
        purges.waitForHoldsBeingPlaced();
        Instant now = clock.instant();
        PurgeCutoffs cutoffs =
                applied.policy().cutoffs(now, BusinessCalendar.standard().zone());
        List<Map.Entry<CustomerCompanyId, String>> due = endedCompanies.due(cutoffs.contractsEndedBefore());
        List<CustomerCompanyId> ended = due.stream().map(Map.Entry::getKey).toList();
        List<EndedCompanyPurge> companies = due.stream()
                .map(company -> new EndedCompanyPurge(
                        company.getValue(),
                        purges.deleteRequestsOf(company.getKey(), ended),
                        assets.deleteHeldByCompany(company.getKey()),
                        purges.anonymizeCustomersOf(company.getKey(), now)))
                .filter(EndedCompanyPurge::removedAnything)
                .toList();
        List<RequestKey> requests = new ArrayList<>(purges.deleteRequests(cutoffs.requestsDoneBefore()));
        companies.forEach(company -> requests.addAll(company.requests()));
        int attachments = purges.deleteAttachments(cutoffs.attachmentsUploadedBefore());
        int files = serviceFiles.deleteExpiredBefore(cutoffs.serviceFilesExpiredBefore());
        users.findById(applied.setBy())
                .map(actor -> new DataPurged(
                        actor,
                        requests,
                        attachments,
                        files,
                        companies.stream().map(EndedCompanyPurge::company).toList(),
                        companies.stream().mapToInt(EndedCompanyPurge::assets).sum(),
                        companies.stream()
                                .mapToInt(EndedCompanyPurge::anonymizedCustomers)
                                .sum()))
                .filter(purged -> !purged.isEmpty())
                .ifPresent(events::publishEvent);
    }
}
