package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.Mail;
import com.example.backend.integration.notification.domain.QueuedMail;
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
public class QueuedOutbox implements Outbox {

    static final Duration CLAIM = Duration.ofMinutes(5);

    static final int BATCH = 100;

    static final Duration KEEP_GIVEN_UP = Duration.ofDays(30);

    private static final Logger LOG = LoggerFactory.getLogger(QueuedOutbox.class);

    private final MailQueue queue;
    private final MailCarrier carrier;
    private final Clock clock;
    private final Executor dispatch;

    @Autowired
    QueuedOutbox(MailQueue queue, MailCarrier carrier, Clock clock, MailDispatch dispatch) {
        this(queue, carrier, clock, (Executor) dispatch::dispatch);
    }

    QueuedOutbox(MailQueue queue, MailCarrier carrier, Clock clock, Executor dispatch) {
        this.queue = queue;
        this.carrier = carrier;
        this.clock = clock;
        this.dispatch = dispatch;
    }

    @Override
    public void send(Mail mail) {
        QueuedMail queued = queue.add(mail, clock.instant().plus(CLAIM));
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

    @Scheduled(cron = "${app.mail.retry-schedule}", zone = "Asia/Tokyo")
    public void retryDue() {
        Instant now = clock.instant();
        queue.forgetGivenUpBefore(now.minus(KEEP_GIVEN_UP));
        for (QueuedMail mail : queue.claimDue(now, now.plus(CLAIM), BATCH)) {
            attempt(mail);
        }
    }

    private void attempt(QueuedMail mail) {
        try {
            carrier.carry(mail.mail());
            queue.remove(mail.id());
        } catch (RuntimeException e) {
            fail(mail.failedOnce(), String.valueOf(e.getMessage()));
        }
    }

    private void fail(QueuedMail mail, String error) {
        Instant now = clock.instant();
        if (mail.hasRunOutOfAttempts()) {
            queue.giveUp(mail, now);
            LOG.info("MAIL_GIVEN_UP {} after {} attempts: {}", mail.id(), mail.attempts(), error);
            return;
        }
        Instant retryAt = now.plus(mail.waitBeforeRetry());
        queue.retryLater(mail, retryAt);
        LOG.info("MAIL_RETRY_SCHEDULED {} at {} after {} attempts: {}", mail.id(), retryAt, mail.attempts(), error);
    }
}
