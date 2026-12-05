package com.example.backend.platform.supportdesk.domain;

import com.example.backend.platform.identity.domain.UserId;

public record WebhookRoute(
        RequestWebhookId webhook, SupportDesk supportDesk, RequestType requestType, UserId reporter) {}
