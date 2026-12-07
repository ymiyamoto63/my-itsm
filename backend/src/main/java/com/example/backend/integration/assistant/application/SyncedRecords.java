package com.example.backend.integration.assistant.application;

import com.example.backend.integration.assistant.domain.Entitlement;
import com.example.backend.integration.assistant.domain.SyncPlan;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public interface SyncedRecords {

    Map<String, String> documentDigests();

    List<Entitlement> entitlements();

    void record(SyncPlan plan, Instant syncedAt);
}
