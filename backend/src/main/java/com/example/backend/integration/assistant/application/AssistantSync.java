package com.example.backend.integration.assistant.application;

import com.example.backend.integration.assistant.domain.SyncPlan;
import java.time.Clock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AssistantSync {

    private final AssistantSources sources;
    private final AssistantStore store;
    private final SyncedRecords records;
    private final Clock clock;

    AssistantSync(AssistantSources sources, AssistantStore store, SyncedRecords records, Clock clock) {
        this.sources = sources;
        this.store = store;
        this.records = records;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.assistant.sync-schedule}")
    public void tick() {
        if (store.isConnected()) {
            synchronize();
        }
    }

    public void synchronize() {
        SyncPlan plan = SyncPlan.between(
                sources.documents(), sources.entitlements(), records.documentDigests(), records.entitlements());
        if (plan.isEmpty()) {
            return;
        }
        store.apply(plan);
        records.record(plan, clock.instant());
    }
}
