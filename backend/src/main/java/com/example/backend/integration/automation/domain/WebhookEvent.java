package com.example.backend.integration.automation.domain;

import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.net.URI;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record WebhookEvent(
        String rule,
        Trigger trigger,
        String request,
        String summary,
        String status,
        StatusCategory statusCategory,
        Priority priority,
        String reporter,
        @Nullable String assignee,
        URI link,
        Instant at) {

    public static WebhookEvent of(
            AutomationRule rule, Trigger trigger, ServiceRequest request, URI baseUrl, Instant at) {
        return new WebhookEvent(
                rule.name(),
                trigger,
                request.key().value(),
                request.content().summary(),
                request.status().name(),
                request.status().category(),
                request.priority(),
                request.reporter().displayName(),
                request.assignee() == null ? null : request.assignee().displayName(),
                baseUrl.resolve("queue/" + request.key().value()),
                at);
    }
}
