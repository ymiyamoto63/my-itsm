package com.example.backend.platform.project.domain;

import com.example.backend.platform.identity.domain.UserId;

public record WebhookRoute(
        RequestWebhookId webhook, ServiceProject project, RequestType requestType, UserId reporter) {}
