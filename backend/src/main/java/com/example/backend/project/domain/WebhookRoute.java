package com.example.backend.project.domain;

import com.example.backend.identity.domain.UserId;

public record WebhookRoute(
        RequestWebhookId webhook, ServiceProject project, RequestType requestType, UserId reporter) {}
