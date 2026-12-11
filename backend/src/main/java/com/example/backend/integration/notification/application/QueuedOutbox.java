package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.Mail;
import com.example.backend.integration.notification.domain.QueuedMail;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class QueuedOutbox implements Outbox {

    static final Duration CLAIM = Duration.ofMinutes(5);

    static final int BATCH = 100;

    private static final Logger LOG = LoggerFactory.getLogger(QueuedOutbox.class);

    private final MailQueue queue;
    private final MailCarrier carrier;
    private final Clock clock;

    QueuedOutbox(MailQueue queue, MailCarrier carrier, Clock clock) {
        this.queue = queue;
        this.carrier = carrier;
        this.clock = clock;
    }

    @Override
    public void send(Mail mail) {
        Instant now = clock.instant();
        attempt(queue.add(mail, now.plus(CLAIM)));
    }

    @Scheduled(cron = "${app.mail.retry-schedule}")
    public void retryDue() {
        Instant now = clock.instant();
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
