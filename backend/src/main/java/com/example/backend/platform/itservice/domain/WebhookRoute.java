package com.example.backend.platform.itservice.domain;

import com.example.backend.platform.identity.domain.UserId;

public record WebhookRoute(RequestWebhookId webhook, ItService itService, RequestType requestType, UserId reporter) {}
