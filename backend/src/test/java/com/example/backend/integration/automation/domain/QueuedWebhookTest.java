package com.example.backend.integration.automation.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.servicedesk.request.domain.RequestId;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class QueuedWebhookTest {

    private static QueuedWebhook failed(int attempts) {
        return new QueuedWebhook(
                UUID.randomUUID(),
                new RuleId(UUID.randomUUID()),
                new RequestId(UUID.randomUUID()),
                URI.create("https://hooks.example.com/desk"),
                Map.of("request", "IT-1"),
                attempts);
    }

    @Test
    void theWaitDoublesAfterEachFailureUpToAnHour() {
        assertThat(failed(1).waitBeforeRetry()).isEqualTo(Duration.ofMinutes(1));
        assertThat(failed(2).waitBeforeRetry()).isEqualTo(Duration.ofMinutes(2));
        assertThat(failed(6).waitBeforeRetry()).isEqualTo(Duration.ofMinutes(32));
        assertThat(failed(7).waitBeforeRetry()).isEqualTo(Duration.ofHours(1));
        assertThat(failed(40).waitBeforeRetry()).isEqualTo(Duration.ofHours(1));
    }

    @Test
    void theTenthFailureEndsTheRetries() {
        assertThat(failed(QueuedWebhook.MAX_ATTEMPTS - 1).hasRunOutOfAttempts()).isFalse();
        assertThat(failed(QueuedWebhook.MAX_ATTEMPTS - 1).failedOnce().hasRunOutOfAttempts())
                .isTrue();
    }

    @Test
    void aFailureKeepsWhereAndWhatTheWebhookSends() {
        QueuedWebhook webhook = failed(3);

        assertThat(webhook.failedOnce())
                .isEqualTo(new QueuedWebhook(
                        webhook.id(), webhook.rule(), webhook.request(), webhook.url(), webhook.payload(), 4));
    }
}
