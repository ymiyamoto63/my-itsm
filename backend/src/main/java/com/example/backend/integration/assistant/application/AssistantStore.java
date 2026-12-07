package com.example.backend.integration.assistant.application;

import com.example.backend.integration.assistant.domain.SyncPlan;

public interface AssistantStore {

    boolean isConnected();

    void apply(SyncPlan plan);
}
