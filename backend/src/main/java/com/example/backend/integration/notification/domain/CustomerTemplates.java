package com.example.backend.integration.notification.domain;

import java.util.Map;

public final class CustomerTemplates {

    private final Map<CustomerEvent, NoticeTemplate> customized;

    public CustomerTemplates(Map<CustomerEvent, NoticeTemplate> customized) {
        this.customized = Map.copyOf(customized);
    }

    public NoticeTemplate of(CustomerEvent event) {
        return customized.getOrDefault(event, event.standard());
    }

    public boolean isCustomized(CustomerEvent event) {
        return customized.containsKey(event);
    }
}
