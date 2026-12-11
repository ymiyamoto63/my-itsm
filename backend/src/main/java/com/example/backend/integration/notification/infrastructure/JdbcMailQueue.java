package com.example.backend.integration.notification.infrastructure;

import com.example.backend.integration.notification.application.MailQueue;
import com.example.backend.integration.notification.domain.Mail;
import com.example.backend.integration.notification.domain.QueuedMail;
import com.example.backend.platform.identity.domain.EmailAddress;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcMailQueue implements MailQueue {

    private final JdbcClient jdbc;

    JdbcMailQueue(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public QueuedMail add(Mail mail, Instant retryAt) {
        EmailAddress replyTo = mail.replyTo();
        UUID id = jdbc.sql("""
                        INSERT INTO outgoing_mails (recipient, reply_to, subject, body, attempts, next_attempt_at)
                        VALUES (:recipient, :replyTo, :subject, :body, 0, :retryAt)
                        RETURNING id
                        """)
                .param("recipient", mail.to().value())
                .param("replyTo", replyTo == null ? null : replyTo.value())
                .param("subject", mail.subject())
                .param("body", mail.body())
                .param("retryAt", retryAt.atOffset(ZoneOffset.UTC))
                .query(UUID.class)
                .single();
        return new QueuedMail(id, mail, 0);
    }

    @Override
    public List<QueuedMail> claimDue(Instant now, Instant claimedUntil, int limit) {
        return jdbc.sql("""
                        UPDATE outgoing_mails SET next_attempt_at = :claimedUntil
                        WHERE id IN (
                            SELECT id FROM outgoing_mails
                            WHERE given_up_at IS NULL AND next_attempt_at <= :now
                            ORDER BY next_attempt_at
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED)
                        RETURNING id, recipient, reply_to, subject, body, attempts
                        """)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .param("claimedUntil", claimedUntil.atOffset(ZoneOffset.UTC))
                .param("limit", limit)
                .query(JdbcMailQueue::queued)
                .list();
    }

    @Override
    public void remove(UUID id) {
        jdbc.sql("DELETE FROM outgoing_mails WHERE id = :id").param("id", id).update();
    }

    @Override
    public void retryLater(QueuedMail mail, Instant retryAt) {
        jdbc.sql("""
                        UPDATE outgoing_mails SET attempts = :attempts, next_attempt_at = :retryAt
                        WHERE id = :id
                        """)
                .param("id", mail.id())
                .param("attempts", mail.attempts())
                .param("retryAt", retryAt.atOffset(ZoneOffset.UTC))
                .update();
    }

    @Override
    public void giveUp(QueuedMail mail, Instant at) {
        jdbc.sql("""
                        UPDATE outgoing_mails SET attempts = :attempts, given_up_at = :at
                        WHERE id = :id
                        """)
                .param("id", mail.id())
                .param("attempts", mail.attempts())
                .param("at", at.atOffset(ZoneOffset.UTC))
                .update();
    }

    @Override
    public void forgetGivenUpBefore(Instant cutoff) {
        jdbc.sql("DELETE FROM outgoing_mails WHERE given_up_at < :cutoff")
                .param("cutoff", cutoff.atOffset(ZoneOffset.UTC))
                .update();
    }

    private static QueuedMail queued(ResultSet rs, int row) throws SQLException {
        String replyTo = rs.getString("reply_to");
        return new QueuedMail(
                rs.getObject("id", UUID.class),
                new Mail(
                        new EmailAddress(rs.getString("recipient")),
                        replyTo == null ? null : new EmailAddress(replyTo),
                        rs.getString("subject"),
                        rs.getString("body")),
                rs.getInt("attempts"));
    }
}
