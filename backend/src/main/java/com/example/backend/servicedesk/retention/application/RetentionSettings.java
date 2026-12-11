package com.example.backend.servicedesk.retention.application;

import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.retention.domain.PurgeCounts;
import com.example.backend.servicedesk.retention.domain.PurgeCutoffs;
import com.example.backend.servicedesk.retention.domain.RetentionChanged;
import com.example.backend.servicedesk.retention.domain.RetentionPolicy;
import com.example.backend.servicedesk.servicefile.application.ServiceFiles;
import com.example.backend.shared.application.AdminOnly;
import java.time.Clock;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class RetentionSettings {

    private static final PurgeCounts NOTHING = new PurgeCounts(0, 0, 0, 0);

    private final RetentionPolicies policies;
    private final Purges purges;
    private final ServiceFiles serviceFiles;
    private final EndedCompanies endedCompanies;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    RetentionSettings(
            RetentionPolicies policies,
            Purges purges,
            ServiceFiles serviceFiles,
            EndedCompanies endedCompanies,
            ApplicationEventPublisher events,
            Clock clock) {
        this.policies = policies;
        this.purges = purges;
        this.serviceFiles = serviceFiles;
        this.endedCompanies = endedCompanies;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public RetentionView view() {
        RetentionPolicy policy = policies.find().map(AppliedPolicy::policy).orElse(null);
        return new RetentionView(policy, policy == null ? NOTHING : due(policy));
    }

    @Transactional(readOnly = true)
    public PurgeCounts preview(RetentionPolicy policy) {
        return due(policy);
    }

    @Transactional
    public void set(@Nullable RetentionPolicy policy, User actor) {
        RetentionPolicy before = policies.find().map(AppliedPolicy::policy).orElse(null);
        if (Objects.equals(before, policy)) {
            return;
        }
        if (policy == null) {
            policies.clear();
        } else {
            policies.save(policy, actor.id());
        }
        events.publishEvent(new RetentionChanged(actor, before, policy));
    }

    private PurgeCounts due(RetentionPolicy policy) {
        PurgeCutoffs cutoffs =
                policy.cutoffs(clock.instant(), BusinessCalendar.standard().zone());
        return new PurgeCounts(
                purges.countRequests(cutoffs.requestsDoneBefore()),
                purges.countAttachments(cutoffs.attachmentsUploadedBefore(), cutoffs.requestsDoneBefore()),
                serviceFiles.countExpiredBefore(cutoffs.serviceFilesExpiredBefore()),
                endedCompanies.due(cutoffs.contractsEndedBefore()).size());
    }
}
