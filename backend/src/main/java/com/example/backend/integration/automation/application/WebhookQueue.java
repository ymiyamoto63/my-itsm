package com.example.backend.integration.automation.application;

import com.example.backend.integration.automation.domain.QueuedWebhook;
import com.example.backend.integration.automation.domain.RuleId;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface WebhookQueue {

    QueuedWebhook add(RuleId rule, RequestId request, URI url, Object payload, Instant retryAt);

    List<QueuedWebhook> claimDue(Instant now, Instant claimedUntil, int limit);

    void remove(UUID id);

    void retryLater(QueuedWebhook webhook, Instant retryAt);

    void giveUp(QueuedWebhook webhook, Instant at);

    void forgetGivenUpBefore(Instant cutoff);
}
