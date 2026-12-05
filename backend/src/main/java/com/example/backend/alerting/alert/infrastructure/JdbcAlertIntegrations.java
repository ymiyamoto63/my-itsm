package com.example.backend.alerting.alert.infrastructure;

import com.example.backend.alerting.alert.application.AlertIntegrations;
import com.example.backend.alerting.alert.domain.AlertIntegration;
import com.example.backend.alerting.alert.domain.AlertIntegrationId;
import com.example.backend.platform.identity.domain.SecretToken;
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
class JdbcAlertIntegrations implements AlertIntegrations {

    private static final String COLUMNS = "id, name, created_at, last_received_at";

    private final JdbcClient jdbc;

    JdbcAlertIntegrations(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<AlertIntegration> findBySupportDesk(SupportDeskId supportDesk) {
        return jdbc.sql("SELECT " + COLUMNS
                        + " FROM alert_integrations WHERE support_desk_id = :supportDesk ORDER BY id")
                .param("supportDesk", supportDesk.value())
                .query(JdbcAlertIntegrations::integration)
                .list();
    }

    @Override
    public AlertIntegration insert(SupportDeskId supportDesk, String name, SecretToken secret) {
        return jdbc.sql("""
                        INSERT INTO alert_integrations (support_desk_id, name, token_hash)
                        VALUES (:supportDesk, :name, :hash)
                        RETURNING\s""" + COLUMNS)
                .param("supportDesk", supportDesk.value())
                .param("name", name)
                .param("hash", secret.hash())
                .query(JdbcAlertIntegrations::integration)
                .single();
    }

    @Override
    public Optional<AlertIntegration> delete(SupportDeskId supportDesk, AlertIntegrationId id) {
        return jdbc.sql("DELETE FROM alert_integrations WHERE id = :id AND support_desk_id = :supportDesk RETURNING "
                        + COLUMNS)
                .param("id", id.value())
                .param("supportDesk", supportDesk.value())
                .query(JdbcAlertIntegrations::integration)
                .optional();
    }

    @Override
    public Optional<Target> receive(SecretToken presented) {
        return jdbc.sql("""
                        UPDATE alert_integrations i SET last_received_at = now()
                        FROM support_desks p
                        WHERE i.token_hash = :hash AND p.id = i.support_desk_id
                        RETURNING i.id, p.id AS support_desk_id, p.key
                        """)
                .param("hash", presented.hash())
                .query((rs, rowNum) -> new Target(
                        new AlertIntegrationId(rs.getObject("id", UUID.class)),
                        new SupportDeskId(rs.getObject("support_desk_id", UUID.class)),
                        new SupportDeskKey(rs.getString("key"))))
                .optional();
    }

    private static AlertIntegration integration(ResultSet rs, int rowNum) throws SQLException {
        OffsetDateTime lastReceived = rs.getObject("last_received_at", OffsetDateTime.class);
        return new AlertIntegration(
                new AlertIntegrationId(rs.getObject("id", UUID.class)),
                rs.getString("name"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                lastReceived == null ? null : lastReceived.toInstant());
    }
}
