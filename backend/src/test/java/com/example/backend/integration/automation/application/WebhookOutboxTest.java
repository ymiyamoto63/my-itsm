package com.example.backend.integration.automation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.backend.integration.automation.domain.QueuedWebhook;
import com.example.backend.integration.automation.domain.RuleId;
import com.example.backend.integration.automation.domain.RuleRun;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class WebhookOutboxTest {

    private static final Instant NOW = Instant.parse("2026-12-14T00:00:00Z");

    private static final RuleId RULE = new RuleId(UUID.randomUUID());

    private static final RequestId REQUEST = new RequestId(UUID.randomUUID());

    private static final URI URL = URI.create("https://hooks.example.com/desk");

    private static final Map<String, String> PAYLOAD = Map.of("request", "IT-1");

    private record Row(
            QueuedWebhook webhook,
            Instant retryAt,
            @Nullable Instant givenUpAt) {}

    private static final class MemoryQueue implements WebhookQueue {

        final Map<UUID, Row> rows = new LinkedHashMap<>();

        @Override
        public QueuedWebhook add(RuleId rule, RequestId request, URI url, Object payload, Instant retryAt) {
            QueuedWebhook queued = new QueuedWebhook(UUID.randomUUID(), rule, request, url, payload, 0);
            rows.put(queued.id(), new Row(queued, retryAt, null));
            return queued;
        }

        @Override
        public List<QueuedWebhook> claimDue(Instant now, Instant claimedUntil, int limit) {
            List<QueuedWebhook> due = rows.values().stream()
                    .filter(row -> row.givenUpAt() == null && !row.retryAt().isAfter(now))
                    .map(Row::webhook)
                    .limit(limit)
                    .toList();
            due.forEach(webhook -> rows.put(webhook.id(), new Row(webhook, claimedUntil, null)));
            return due;
        }

        @Override
        public void remove(UUID id) {
            rows.remove(id);
        }

        @Override
        public void retryLater(QueuedWebhook webhook, Instant retryAt) {
            rows.put(webhook.id(), new Row(webhook, retryAt, null));
        }

        @Override
        public void giveUp(QueuedWebhook webhook, Instant at) {
            rows.put(webhook.id(), new Row(webhook, at, at));
        }

        @Override
        public void forgetGivenUpBefore(Instant cutoff) {
            rows.values().removeIf(row -> {
                Instant givenUpAt = row.givenUpAt();
                return givenUpAt != null && givenUpAt.isBefore(cutoff);
            });
        }

        Row only() {
            assertThat(rows).hasSize(1);
            return rows.values().iterator().next();
        }
    }

    private static final class FlakyWebhooks implements Webhooks {

        int failuresLeft;
        final List<Object> posted = new ArrayList<>();

        FlakyWebhooks(int failures) {
            this.failuresLeft = failures;
        }

        @Override
        public boolean accepts(URI url) {
            return true;
        }

        @Override
        public void post(URI url, Object payload) {
            if (failuresLeft > 0) {
                failuresLeft--;
                throw new IllegalStateException("the webhook " + url + " answered 503");
            }
            posted.add(payload);
        }
    }

    private final MemoryQueue queue = new MemoryQueue();

    private final AutomationRules rules = mock(AutomationRules.class);

    private Instant now = NOW;

    private final Clock clock = new Clock() {
        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    };

    private WebhookOutbox outbox(FlakyWebhooks webhooks) {
        return new WebhookOutbox(queue, webhooks, rules, clock, (Executor) Runnable::run);
    }

    @Test
    void sendingQueuesTheWebhookAndLeavesTheCallToTheDispatch() {
        FlakyWebhooks webhooks = new FlakyWebhooks(0);
        List<Runnable> handedOff = new ArrayList<>();
        WebhookOutbox outbox = new WebhookOutbox(queue, webhooks, rules, clock, handedOff::add);

        outbox.send(RULE, REQUEST, URL, PAYLOAD);

        assertThat(webhooks.posted).isEmpty();
        Row row = queue.only();
        assertThat(row.retryAt()).isEqualTo(NOW.plus(WebhookOutbox.CLAIM));
        assertThat(row.webhook().rule()).isEqualTo(RULE);
        assertThat(row.webhook().request()).isEqualTo(REQUEST);
        assertThat(row.webhook().url()).isEqualTo(URL);
        handedOff.forEach(Runnable::run);
        assertThat(webhooks.posted).containsExactly(PAYLOAD);
        assertThat(queue.rows).isEmpty();
    }

    @Test
    void aWebhookThatFailsWaitsAMinuteBeforeTheNextTry() {
        FlakyWebhooks webhooks = new FlakyWebhooks(1);

        outbox(webhooks).send(RULE, REQUEST, URL, PAYLOAD);

        Row row = queue.only();
        assertThat(row.webhook().attempts()).isEqualTo(1);
        assertThat(row.retryAt()).isEqualTo(NOW.plus(Duration.ofMinutes(1)));
        assertThat(webhooks.posted).isEmpty();
        verify(rules, never()).recordRun(any(), any(), any(), anyString());
    }

    @Test
    void aRetryWaitsUntilItIsDueAndThenSendsTheWebhook() {
        FlakyWebhooks webhooks = new FlakyWebhooks(1);
        WebhookOutbox outbox = outbox(webhooks);
        outbox.send(RULE, REQUEST, URL, PAYLOAD);

        now = NOW.plusSeconds(59);
        outbox.retryDue();
        assertThat(webhooks.posted).isEmpty();

        now = NOW.plusSeconds(60);
        outbox.retryDue();
        assertThat(webhooks.posted).containsExactly(PAYLOAD);
        assertThat(queue.rows).isEmpty();
    }

    @Test
    void aSecondFailureWaitsTwiceAsLong() {
        FlakyWebhooks webhooks = new FlakyWebhooks(2);
        WebhookOutbox outbox = outbox(webhooks);
        outbox.send(RULE, REQUEST, URL, PAYLOAD);

        now = NOW.plus(Duration.ofMinutes(1));
        outbox.retryDue();

        Row row = queue.only();
        assertThat(row.webhook().attempts()).isEqualTo(2);
        assertThat(row.retryAt()).isEqualTo(now.plus(Duration.ofMinutes(2)));
    }

    @Test
    void theTenthFailureGivesUpAndRecordsAFailedRunOfTheRule() {
        FlakyWebhooks webhooks = new FlakyWebhooks(QueuedWebhook.MAX_ATTEMPTS + 1);
        WebhookOutbox outbox = outbox(webhooks);
        outbox.send(RULE, REQUEST, URL, PAYLOAD);
        for (int attempt = 2; attempt <= QueuedWebhook.MAX_ATTEMPTS; attempt++) {
            now = queue.only().retryAt();
            outbox.retryDue();
        }

        Row row = queue.only();
        assertThat(row.webhook().attempts()).isEqualTo(QueuedWebhook.MAX_ATTEMPTS);
        assertThat(row.givenUpAt()).isEqualTo(now);
        verify(rules)
                .recordRun(
                        RULE,
                        REQUEST,
                        RuleRun.Outcome.FAILED,
                        "gave up after 10 attempts: the webhook " + URL + " answered 503");

        now = now.plus(Duration.ofDays(1));
        outbox.retryDue();
        assertThat(webhooks.failuresLeft).isEqualTo(1);
    }

    @Test
    void aGivenUpWebhookIsForgottenAfterThirtyDays() {
        FlakyWebhooks webhooks = new FlakyWebhooks(QueuedWebhook.MAX_ATTEMPTS);
        WebhookOutbox outbox = outbox(webhooks);
        outbox.send(RULE, REQUEST, URL, PAYLOAD);
        for (int attempt = 2; attempt <= QueuedWebhook.MAX_ATTEMPTS; attempt++) {
            now = queue.only().retryAt();
            outbox.retryDue();
        }
        Instant givenUpAt = now;

        now = givenUpAt.plus(WebhookOutbox.KEEP_GIVEN_UP);
        outbox.retryDue();
        assertThat(queue.rows).hasSize(1);

        now = givenUpAt.plus(WebhookOutbox.KEEP_GIVEN_UP).plusSeconds(1);
        outbox.retryDue();
        assertThat(queue.rows).isEmpty();
    }

    @Test
    void oneRetryRoundSendsAtMostOneBatch() {
        FlakyWebhooks webhooks = new FlakyWebhooks(WebhookOutbox.BATCH + 1);
        WebhookOutbox outbox = outbox(webhooks);
        for (int i = 0; i <= WebhookOutbox.BATCH; i++) {
            outbox.send(RULE, REQUEST, URL, PAYLOAD);
        }

        now = NOW.plus(Duration.ofMinutes(1));
        outbox.retryDue();

        assertThat(webhooks.posted).hasSize(WebhookOutbox.BATCH);
    }

    @Test
    void aWebhookSentInATransactionIsHandedOffOnlyAfterTheCommit() {
        FlakyWebhooks webhooks = new FlakyWebhooks(0);
        List<Runnable> handedOff = new ArrayList<>();
        WebhookOutbox outbox = new WebhookOutbox(queue, webhooks, rules, clock, handedOff::add);

        TransactionSynchronizationManager.initSynchronization();
        try {
            outbox.send(RULE, REQUEST, URL, PAYLOAD);
            assertThat(handedOff).isEmpty();
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        assertThat(handedOff).hasSize(1);
        handedOff.forEach(Runnable::run);
        assertThat(webhooks.posted).containsExactly(PAYLOAD);
    }
}
