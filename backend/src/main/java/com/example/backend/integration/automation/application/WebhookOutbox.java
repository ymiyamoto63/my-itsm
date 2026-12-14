package com.example.backend.integration.automation.application;

import com.example.backend.integration.automation.domain.QueuedWebhook;
import com.example.backend.integration.automation.domain.RuleId;
import com.example.backend.integration.automation.domain.RuleRun;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class WebhookOutbox {

    static final Duration CLAIM = Duration.ofMinutes(5);

    static final int BATCH = 100;

    static final Duration KEEP_GIVEN_UP = Duration.ofDays(30);

    private static final Logger LOG = LoggerFactory.getLogger(WebhookOutbox.class);

    private final WebhookQueue queue;
    private final Webhooks webhooks;
    private final AutomationRules rules;
    private final Clock clock;
    private final Executor dispatch;

    @Autowired
    WebhookOutbox(WebhookQueue queue, Webhooks webhooks, AutomationRules rules, Clock clock, WebhookDispatch dispatch) {
        this(queue, webhooks, rules, clock, (Executor) dispatch::dispatch);
    }

    WebhookOutbox(WebhookQueue queue, Webhooks webhooks, AutomationRules rules, Clock clock, Executor dispatch) {
        this.queue = queue;
        this.webhooks = webhooks;
        this.rules = rules;
        this.clock = clock;
        this.dispatch = dispatch;
    }

    void send(RuleId rule, RequestId request, URI url, Object payload) {
        QueuedWebhook queued =
                queue.add(rule, request, url, payload, clock.instant().plus(CLAIM));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch.execute(() -> attempt(queued));
                }
            });
        } else {
            dispatch.execute(() -> attempt(queued));
        }
    }

    @Scheduled(cron = "${app.automation.webhooks.retry-schedule}", zone = "Asia/Tokyo")
    public void retryDue() {
        Instant now = clock.instant();
        queue.forgetGivenUpBefore(now.minus(KEEP_GIVEN_UP));
        for (QueuedWebhook webhook : queue.claimDue(now, now.plus(CLAIM), BATCH)) {
            attempt(webhook);
        }
    }

    private void attempt(QueuedWebhook webhook) {
        try {
            webhooks.post(webhook.url(), webhook.payload());
            queue.remove(webhook.id());
        } catch (RuntimeException e) {
            fail(webhook.failedOnce(), String.valueOf(e.getMessage()));
        }
    }

    private void fail(QueuedWebhook webhook, String error) {
        Instant now = clock.instant();
        if (webhook.hasRunOutOfAttempts()) {
            queue.giveUp(webhook, now);
            rules.recordRun(
                    webhook.rule(),
                    webhook.request(),
                    RuleRun.Outcome.FAILED,
                    "gave up after " + webhook.attempts() + " attempts: " + error);
            LOG.info("WEBHOOK_GIVEN_UP {} after {} attempts: {}", webhook.id(), webhook.attempts(), error);
            return;
        }
        Instant retryAt = now.plus(webhook.waitBeforeRetry());
        queue.retryLater(webhook, retryAt);
        LOG.info(
                "WEBHOOK_RETRY_SCHEDULED {} at {} after {} attempts: {}",
                webhook.id(),
                retryAt,
                webhook.attempts(),
                error);
    }
}
