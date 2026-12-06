package com.example.backend.platform.itservice.infrastructure;

import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.RequestWebhooks;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.itservice.domain.RequestWebhook;
import com.example.backend.platform.itservice.domain.RequestWebhookId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRequestWebhooks implements RequestWebhooks {

    private static final String COLUMNS = "id, name, request_type_id, created_at, last_received_at";

    private final JdbcClient jdbc;
    private final Clock clock;

    JdbcRequestWebhooks(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public List<RequestWebhook> findByItService(ItServiceId itService) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM request_webhooks WHERE service_id = :itService ORDER BY id")
                .param("itService", itService.value())
                .query(JdbcRequestWebhooks::webhook)
                .list();
    }

    @Override
    public RequestWebhook insert(
            ItServiceId itService, String name, RequestTypeId requestType, UserId reporter, SecretToken secret) {
        return jdbc.sql("""
                        INSERT INTO request_webhooks (service_id, request_type_id, name, token_hash, reporter_id)
                        VALUES (:itService, :requestType, :name, :hash, :reporter)
                        RETURNING\s""" + COLUMNS)
                .param("itService", itService.value())
                .param("requestType", requestType.value())
                .param("name", name)
                .param("hash", secret.hash())
                .param("reporter", reporter.value())
                .query(JdbcRequestWebhooks::webhook)
                .single();
    }

    @Override
    public Optional<RequestWebhook> delete(ItServiceId itService, RequestWebhookId id) {
        return jdbc.sql("DELETE FROM request_webhooks WHERE id = :id AND service_id = :itService RETURNING " + COLUMNS)
                .param("id", id.value())
                .param("itService", itService.value())
                .query(JdbcRequestWebhooks::webhook)
                .optional();
    }

    @Override
    public boolean usesRequestType(RequestTypeId requestType) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM request_webhooks WHERE request_type_id = :requestType)")
                .param("requestType", requestType.value())
                .query(Boolean.class)
                .single();
    }

    @Override
    public Optional<Target> receive(SecretToken presented) {
        return jdbc.sql("""
                        UPDATE request_webhooks w SET last_received_at = :now
                        FROM services p
                        WHERE w.token_hash = :hash AND p.id = w.service_id
                        RETURNING w.id, p.key, w.request_type_id, w.reporter_id
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("hash", presented.hash())
                .query((rs, rowNum) -> new Target(
                        new RequestWebhookId(rs.getObject("id", UUID.class)),
                        new ItServiceKey(rs.getString("key")),
                        new RequestTypeId(rs.getObject("request_type_id", UUID.class)),
                        new UserId(rs.getObject("reporter_id", UUID.class))))
                .optional();
    }

    private static RequestWebhook webhook(ResultSet rs, int rowNum) throws SQLException {
        OffsetDateTime lastReceived = rs.getObject("last_received_at", OffsetDateTime.class);
        return new RequestWebhook(
                new RequestWebhookId(rs.getObject("id", UUID.class)),
                rs.getString("name"),
                new RequestTypeId(rs.getObject("request_type_id", UUID.class)),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                lastReceived == null ? null : lastReceived.toInstant());
    }
}
