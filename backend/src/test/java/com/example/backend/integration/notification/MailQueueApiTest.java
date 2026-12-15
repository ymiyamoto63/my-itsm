package com.example.backend.integration.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import com.example.backend.integration.notification.application.QueuedOutbox;
import com.example.backend.integration.notification.domain.Mail;
import com.example.backend.platform.identity.domain.EmailAddress;
import java.time.Duration;
import java.time.ZoneOffset;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class MailQueueApiTest extends ApiTest {

    @Autowired
    private QueuedOutbox outbox;

    @Autowired
    private PlatformTransactionManager transactions;

    private String recipient(String name) {
        return name + System.nanoTime() + "@example.com";
    }

    private void queue(String recipient, Duration retryIn, @Nullable Duration givenUpAgo) {
        jdbc.sql("""
                        INSERT INTO outgoing_mails
                            (recipient, subject, body, attempts, next_attempt_at, given_up_at)
                        VALUES (:recipient, '再送', '本文', 1, :retryAt, :givenUpAt)
                        """)
                .param("recipient", recipient)
                .param("retryAt", time.instant().plus(retryIn).atOffset(ZoneOffset.UTC))
                .param(
                        "givenUpAt",
                        givenUpAgo == null
                                ? null
                                : time.instant().minus(givenUpAgo).atOffset(ZoneOffset.UTC))
                .update();
    }

    private int queued(String recipient) {
        return jdbc.sql("SELECT count(*) FROM outgoing_mails WHERE recipient = :recipient")
                .param("recipient", recipient)
                .query(Integer.class)
                .single();
    }

    @Test
    @Requirement(id = "R69-0-267")
    void aMailThatGoesOutAtOnceLeavesNothingQueued() {
        String recipient = recipient("sent");

        outbox.send(new Mail(new EmailAddress(recipient), null, "すぐ送る", "本文"));

        assertThat(mailpit.receivedBy(recipient))
                .extracting(ReceivedMail::subject)
                .containsExactly("すぐ送る");
        assertThat(queued(recipient)).isZero();
    }

    @Test
    @Requirement(id = "R69-0-267")
    void aQueuedMailGoesOutOnceItsRetryIsDue() {
        String recipient = recipient("retried");
        queue(recipient, Duration.ofMinutes(2), null);

        outbox.retryDue();
        assertThat(mailpit.receivedBy(recipient)).isEmpty();

        time.advance(Duration.ofMinutes(2));
        outbox.retryDue();
        assertThat(mailpit.receivedBy(recipient))
                .extracting(ReceivedMail::subject)
                .containsExactly("再送");
        assertThat(queued(recipient)).isZero();
    }

    @Test
    @Requirement(id = "R69-0-268")
    void aMailThatWasGivenUpStaysQueuedAndUnsent() {
        String recipient = recipient("given.up");
        queue(recipient, Duration.ofMinutes(-10), Duration.ofMinutes(5));

        outbox.retryDue();

        assertThat(mailpit.receivedBy(recipient)).isEmpty();
        assertThat(queued(recipient)).isOne();
    }

    @Test
    @Requirement(id = "R69-0-266", value = "メールは変更が確定した後に送り、取り消された変更のメールは送らない")
    void aMailGoesOutOnlyAfterTheChangeThatQueuedItCommits() {
        String recipient = recipient("committed");

        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            outbox.send(new Mail(new EmailAddress(recipient), null, "コミットの後", "本文"));
            assertThat(mailpit.receivedBy(recipient)).isEmpty();
        });

        assertThat(mailpit.receivedBy(recipient))
                .extracting(ReceivedMail::subject)
                .containsExactly("コミットの後");
        assertThat(queued(recipient)).isZero();
    }

    @Test
    @Requirement(id = "R69-0-266")
    void aMailOfAChangeThatRollsBackIsNeitherQueuedNorSent() {
        String recipient = recipient("rolled.back");

        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            outbox.send(new Mail(new EmailAddress(recipient), null, "取り消し", "本文"));
            status.setRollbackOnly();
        });

        assertThat(queued(recipient)).isZero();
        assertThat(mailpit.receivedBy(recipient)).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-268")
    void aGivenUpMailIsForgottenAfterThirtyDays() {
        String kept = recipient("given.up.kept");
        String forgotten = recipient("given.up.forgotten");
        queue(kept, Duration.ofDays(-29), Duration.ofDays(29));
        queue(forgotten, Duration.ofDays(-31), Duration.ofDays(31));

        outbox.retryDue();

        assertThat(queued(kept)).isOne();
        assertThat(queued(forgotten)).isZero();
    }
}
