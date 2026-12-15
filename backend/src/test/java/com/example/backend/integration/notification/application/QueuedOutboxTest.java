package com.example.backend.integration.notification.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.integration.notification.domain.Mail;
import com.example.backend.integration.notification.domain.QueuedMail;
import com.example.backend.platform.identity.domain.EmailAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class QueuedOutboxTest {

    private static final Instant NOW = Instant.parse("2026-12-11T00:00:00Z");

    private static final Mail MAIL = new Mail(new EmailAddress("customer@example.com"), null, "件名", "本文");

    private record Row(
            QueuedMail mail, Instant retryAt, @Nullable Instant givenUpAt) {}

    private static final class MemoryQueue implements MailQueue {

        final Map<UUID, Row> rows = new LinkedHashMap<>();

        @Override
        public QueuedMail add(Mail mail, Instant retryAt) {
            QueuedMail queued = new QueuedMail(UUID.randomUUID(), mail, 0);
            rows.put(queued.id(), new Row(queued, retryAt, null));
            return queued;
        }

        @Override
        public List<QueuedMail> claimDue(Instant now, Instant claimedUntil, int limit) {
            List<QueuedMail> due = rows.values().stream()
                    .filter(row -> row.givenUpAt() == null && !row.retryAt().isAfter(now))
                    .map(Row::mail)
                    .limit(limit)
                    .toList();
            due.forEach(mail -> rows.put(mail.id(), new Row(mail, claimedUntil, null)));
            return due;
        }

        @Override
        public void remove(UUID id) {
            rows.remove(id);
        }

        @Override
        public void retryLater(QueuedMail mail, Instant retryAt) {
            rows.put(mail.id(), new Row(mail, retryAt, null));
        }

        @Override
        public void giveUp(QueuedMail mail, Instant at) {
            rows.put(mail.id(), new Row(mail, at, at));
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

    private static final class FlakyCarrier implements MailCarrier {

        int failuresLeft;
        final List<Mail> carried = new ArrayList<>();

        FlakyCarrier(int failures) {
            this.failuresLeft = failures;
        }

        @Override
        public void carry(Mail mail) {
            if (failuresLeft > 0) {
                failuresLeft--;
                throw new MailSendException("SMTP は応答しません");
            }
            carried.add(mail);
        }
    }

    private final MemoryQueue queue = new MemoryQueue();

    private Instant now = NOW;

    private QueuedOutbox outbox(FlakyCarrier carrier) {
        return new QueuedOutbox(
                queue,
                carrier,
                new Clock() {
                    @Override
                    public Instant instant() {
                        return now;
                    }

                    @Override
                    public java.time.ZoneId getZone() {
                        return ZoneOffset.UTC;
                    }

                    @Override
                    public Clock withZone(java.time.ZoneId zone) {
                        return this;
                    }
                },
                (Executor) Runnable::run);
    }

    @Test
    void sendingQueuesTheMailAndLeavesTheMailServerToTheDispatch() {
        FlakyCarrier carrier = new FlakyCarrier(0);
        List<Runnable> handedOff = new ArrayList<>();
        QueuedOutbox outbox = new QueuedOutbox(queue, carrier, Clock.fixed(NOW, ZoneOffset.UTC), handedOff::add);

        outbox.send(MAIL);

        assertThat(carrier.carried).isEmpty();
        assertThat(queue.only().retryAt()).isEqualTo(NOW.plus(QueuedOutbox.CLAIM));
        handedOff.forEach(Runnable::run);
        assertThat(carrier.carried).containsExactly(MAIL);
        assertThat(queue.rows).isEmpty();
    }

    @Test
    void aMailThatGoesOutAtOnceLeavesNothingQueued() {
        FlakyCarrier carrier = new FlakyCarrier(0);

        outbox(carrier).send(MAIL);

        assertThat(carrier.carried).containsExactly(MAIL);
        assertThat(queue.rows).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-267")
    void aMailThatFailsWaitsAMinuteBeforeTheNextTry() {
        FlakyCarrier carrier = new FlakyCarrier(1);

        outbox(carrier).send(MAIL);

        Row row = queue.only();
        assertThat(row.mail().attempts()).isEqualTo(1);
        assertThat(row.retryAt()).isEqualTo(NOW.plus(Duration.ofMinutes(1)));
        assertThat(carrier.carried).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-267")
    void aRetryWaitsUntilItIsDueAndThenSendsTheMail() {
        FlakyCarrier carrier = new FlakyCarrier(1);
        QueuedOutbox outbox = outbox(carrier);
        outbox.send(MAIL);

        now = NOW.plusSeconds(59);
        outbox.retryDue();
        assertThat(carrier.carried).isEmpty();

        now = NOW.plusSeconds(60);
        outbox.retryDue();
        assertThat(carrier.carried).containsExactly(MAIL);
        assertThat(queue.rows).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-267")
    void aSecondFailureWaitsTwiceAsLong() {
        FlakyCarrier carrier = new FlakyCarrier(2);
        QueuedOutbox outbox = outbox(carrier);
        outbox.send(MAIL);

        now = NOW.plus(Duration.ofMinutes(1));
        outbox.retryDue();

        Row row = queue.only();
        assertThat(row.mail().attempts()).isEqualTo(2);
        assertThat(row.retryAt()).isEqualTo(now.plus(Duration.ofMinutes(2)));
    }

    @Test
    @Requirement(id = "R69-0-268", value = "10 回続けて送れなかったメールは送り直しをやめ、30 日間残してから消す")
    void theTenthFailureGivesUpAndKeepsTheMailForInspection() {
        FlakyCarrier carrier = new FlakyCarrier(QueuedMail.MAX_ATTEMPTS + 1);
        QueuedOutbox outbox = outbox(carrier);
        outbox.send(MAIL);
        for (int attempt = 2; attempt <= QueuedMail.MAX_ATTEMPTS; attempt++) {
            now = queue.only().retryAt();
            outbox.retryDue();
        }

        Row row = queue.only();
        assertThat(row.mail().attempts()).isEqualTo(QueuedMail.MAX_ATTEMPTS);
        assertThat(row.givenUpAt()).isEqualTo(now);

        now = now.plus(Duration.ofDays(1));
        outbox.retryDue();
        assertThat(carrier.failuresLeft).isEqualTo(1);
    }

    @Test
    void oneRetryRoundSendsAtMostOneBatch() {
        FlakyCarrier carrier = new FlakyCarrier(QueuedOutbox.BATCH + 1);
        QueuedOutbox outbox = outbox(carrier);
        for (int i = 0; i <= QueuedOutbox.BATCH; i++) {
            outbox.send(MAIL);
        }

        now = NOW.plus(Duration.ofMinutes(1));
        outbox.retryDue();

        assertThat(carrier.carried).hasSize(QueuedOutbox.BATCH);
    }

    @Test
    @Requirement(id = "R69-0-266")
    void aMailSentInATransactionIsHandedOffOnlyAfterTheCommit() {
        FlakyCarrier carrier = new FlakyCarrier(0);
        List<Runnable> handedOff = new ArrayList<>();
        QueuedOutbox outbox = new QueuedOutbox(queue, carrier, Clock.fixed(NOW, ZoneOffset.UTC), handedOff::add);

        TransactionSynchronizationManager.initSynchronization();
        try {
            outbox.send(MAIL);
            assertThat(handedOff).isEmpty();
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        assertThat(handedOff).hasSize(1);
        handedOff.forEach(Runnable::run);
        assertThat(carrier.carried).containsExactly(MAIL);
    }
}
