package com.example.backend.integration.automation.infrastructure;

import com.example.backend.integration.automation.application.WebhookQueue;
import com.example.backend.integration.automation.domain.QueuedWebhook;
import com.example.backend.integration.automation.domain.RuleId;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.net.URI;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
class JdbcWebhookQueue implements WebhookQueue {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcWebhookQueue(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public QueuedWebhook add(RuleId rule, RequestId request, URI url, Object payload, Instant retryAt) {
        UUID id = jdbc.sql("""
                        INSERT INTO outgoing_webhooks (rule_id, request_id, url, payload, attempts, next_attempt_at)
                        VALUES (:rule, :request, :url, :payload, 0, :retryAt)
                        RETURNING id
                        """)
                .param("rule", rule.value())
                .param("request", request.value())
                .param("url", url.toString())
                .param("payload", json.writeValueAsString(payload))
                .param("retryAt", retryAt.atOffset(ZoneOffset.UTC))
                .query(UUID.class)
                .single();
        return new QueuedWebhook(id, rule, request, url, payload, 0);
    }

    @Override
    public List<QueuedWebhook> claimDue(Instant now, Instant claimedUntil, int limit) {
        return jdbc.sql("""
                        UPDATE outgoing_webhooks SET next_attempt_at = :claimedUntil
                        WHERE id IN (
                            SELECT id FROM outgoing_webhooks
                            WHERE given_up_at IS NULL AND next_attempt_at <= :now
                            ORDER BY next_attempt_at
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED)
                        RETURNING id, rule_id, request_id, url, payload, attempts
                        """)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .param("claimedUntil", claimedUntil.atOffset(ZoneOffset.UTC))
                .param("limit", limit)
                .query(this::queued)
                .list();
    }

    @Override
    public void remove(UUID id) {
        jdbc.sql("DELETE FROM outgoing_webhooks WHERE id = :id").param("id", id).update();
    }

    @Override
    public void retryLater(QueuedWebhook webhook, Instant retryAt) {
        jdbc.sql("""
                        UPDATE outgoing_webhooks SET attempts = :attempts, next_attempt_at = :retryAt
                        WHERE id = :id
                        """)
                .param("id", webhook.id())
                .param("attempts", webhook.attempts())
                .param("retryAt", retryAt.atOffset(ZoneOffset.UTC))
                .update();
    }

    @Override
    public void giveUp(QueuedWebhook webhook, Instant at) {
        jdbc.sql("""
                        UPDATE outgoing_webhooks SET attempts = :attempts, given_up_at = :at
                        WHERE id = :id
                        """)
                .param("id", webhook.id())
                .param("attempts", webhook.attempts())
                .param("at", at.atOffset(ZoneOffset.UTC))
                .update();
    }

    @Override
    public void forgetGivenUpBefore(Instant cutoff) {
        jdbc.sql("DELETE FROM outgoing_webhooks WHERE given_up_at < :cutoff")
                .param("cutoff", cutoff.atOffset(ZoneOffset.UTC))
                .update();
    }

    private QueuedWebhook queued(ResultSet rs, int row) throws SQLException {
        return new QueuedWebhook(
                rs.getObject("id", UUID.class),
                new RuleId(rs.getObject("rule_id", UUID.class)),
                new RequestId(rs.getObject("request_id", UUID.class)),
                URI.create(rs.getString("url")),
                json.readTree(rs.getString("payload")),
                rs.getInt("attempts"));
    }
}
