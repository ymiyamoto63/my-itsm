package com.example.backend.platform.supportdesk.infrastructure;

import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.application.RequestWebhooks;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.RequestWebhook;
import com.example.backend.platform.supportdesk.domain.RequestWebhookId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import java.sql.ResultSet;
import java.sql.SQLException;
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

    JdbcRequestWebhooks(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<RequestWebhook> findBySupportDesk(SupportDeskId supportDesk) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM request_webhooks WHERE support_desk_id = :supportDesk ORDER BY id")
                .param("supportDesk", supportDesk.value())
                .query(JdbcRequestWebhooks::webhook)
                .list();
    }

    @Override
    public RequestWebhook insert(
            SupportDeskId supportDesk, String name, RequestTypeId requestType, UserId reporter, SecretToken secret) {
        return jdbc.sql("""
                        INSERT INTO request_webhooks (support_desk_id, request_type_id, name, token_hash, reporter_id)
                        VALUES (:supportDesk, :requestType, :name, :hash, :reporter)
                        RETURNING\s""" + COLUMNS)
                .param("supportDesk", supportDesk.value())
                .param("requestType", requestType.value())
                .param("name", name)
                .param("hash", secret.hash())
                .param("reporter", reporter.value())
                .query(JdbcRequestWebhooks::webhook)
                .single();
    }

    @Override
    public Optional<RequestWebhook> delete(SupportDeskId supportDesk, RequestWebhookId id) {
        return jdbc.sql("DELETE FROM request_webhooks WHERE id = :id AND support_desk_id = :supportDesk RETURNING "
                        + COLUMNS)
                .param("id", id.value())
                .param("supportDesk", supportDesk.value())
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
                        UPDATE request_webhooks w SET last_received_at = now()
                        FROM support_desks p
                        WHERE w.token_hash = :hash AND p.id = w.support_desk_id
                        RETURNING w.id, p.key, w.request_type_id, w.reporter_id
                        """)
                .param("hash", presented.hash())
                .query((rs, rowNum) -> new Target(
                        new RequestWebhookId(rs.getObject("id", UUID.class)),
                        new SupportDeskKey(rs.getString("key")),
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
