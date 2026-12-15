package com.example.backend.integration.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.EmailAddress;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class QueuedMailTest {

    private static QueuedMail failed(int attempts) {
        return new QueuedMail(
                UUID.randomUUID(), new Mail(new EmailAddress("a@example.com"), null, "件名", "本文"), attempts);
    }

    @Test
    @Requirement(id = "R69-0-267", value = "送れなかったメールは 1 分後から待ち時間を倍にしながら、最長 1 時間の間を空けて送り直し、届いたら送信待ちから消える")
    void theWaitDoublesAfterEachFailureUpToAnHour() {
        assertThat(failed(1).waitBeforeRetry()).isEqualTo(Duration.ofMinutes(1));
        assertThat(failed(2).waitBeforeRetry()).isEqualTo(Duration.ofMinutes(2));
        assertThat(failed(6).waitBeforeRetry()).isEqualTo(Duration.ofMinutes(32));
        assertThat(failed(7).waitBeforeRetry()).isEqualTo(Duration.ofHours(1));
        assertThat(failed(40).waitBeforeRetry()).isEqualTo(Duration.ofHours(1));
    }

    @Test
    @Requirement(id = "R69-0-268")
    void theTenthFailureEndsTheRetries() {
        assertThat(failed(QueuedMail.MAX_ATTEMPTS - 1).hasRunOutOfAttempts()).isFalse();
        assertThat(failed(QueuedMail.MAX_ATTEMPTS - 1).failedOnce().hasRunOutOfAttempts())
                .isTrue();
    }
}
