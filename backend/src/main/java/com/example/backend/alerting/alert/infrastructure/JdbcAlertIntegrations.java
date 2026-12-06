package com.example.backend.alerting.alert.infrastructure;

import com.example.backend.alerting.alert.application.AlertIntegrations;
import com.example.backend.alerting.alert.domain.AlertIntegration;
import com.example.backend.alerting.alert.domain.AlertIntegrationId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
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
class JdbcAlertIntegrations implements AlertIntegrations {

    private static final String COLUMNS = "id, name, created_at, last_received_at";

    private final JdbcClient jdbc;
    private final Clock clock;

    JdbcAlertIntegrations(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public List<AlertIntegration> findByItService(ItServiceId itService) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM alert_integrations WHERE service_id = :itService ORDER BY id")
                .param("itService", itService.value())
                .query(JdbcAlertIntegrations::integration)
                .list();
    }

    @Override
    public AlertIntegration insert(ItServiceId itService, String name, SecretToken secret) {
        return jdbc.sql("""
                        INSERT INTO alert_integrations (service_id, name, token_hash)
                        VALUES (:itService, :name, :hash)
                        RETURNING\s""" + COLUMNS)
                .param("itService", itService.value())
                .param("name", name)
                .param("hash", secret.hash())
                .query(JdbcAlertIntegrations::integration)
                .single();
    }

    @Override
    public Optional<AlertIntegration> delete(ItServiceId itService, AlertIntegrationId id) {
        return jdbc.sql("DELETE FROM alert_integrations WHERE id = :id AND service_id = :itService RETURNING "
                        + COLUMNS)
                .param("id", id.value())
                .param("itService", itService.value())
                .query(JdbcAlertIntegrations::integration)
                .optional();
    }

    @Override
    public Optional<Target> receive(SecretToken presented) {
        return jdbc.sql("""
                        UPDATE alert_integrations i SET last_received_at = :now
                        FROM services p
                        WHERE i.token_hash = :hash AND p.id = i.service_id
                        RETURNING i.id, p.id AS service_id, p.key
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("hash", presented.hash())
                .query((rs, rowNum) -> new Target(
                        new AlertIntegrationId(rs.getObject("id", UUID.class)),
                        new ItServiceId(rs.getObject("service_id", UUID.class)),
                        new ItServiceKey(rs.getString("key"))))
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
