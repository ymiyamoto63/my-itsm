package com.example.backend.alerting.alert.infrastructure;

import com.example.backend.alerting.alert.application.AlertIntegrations;
import com.example.backend.alerting.alert.application.Alerts;
import com.example.backend.alerting.alert.domain.Alert;
import com.example.backend.alerting.alert.domain.AlertId;
import com.example.backend.alerting.alert.domain.AlertIntegrationId;
import com.example.backend.alerting.alert.domain.AlertStatus;
import com.example.backend.alerting.alert.domain.DueEscalation;
import com.example.backend.alerting.alert.domain.EscalationStep;
import com.example.backend.alerting.alert.domain.EscalationTarget;
import com.example.backend.alerting.alert.domain.IncomingAlert;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcAlerts implements Alerts {

    private static final String SELECT = """
            SELECT a.id, p.key AS service_key, a.alias, a.message, a.description, a.priority, a.status,
                   a.occurrences, a.created_at, a.last_occurred_at, a.responder_id, a.acknowledged_by,
                   a.acknowledged_at, a.closed_by, a.closed_at, r.number AS request_number,
                   (SELECT count(*) FROM alert_escalations e WHERE e.alert_id = a.id) AS escalations
            FROM alerts a
            JOIN services p ON p.id = a.service_id
            LEFT JOIN service_requests r ON r.id = a.request_id
            """;

    private final JdbcClient jdbc;
    private final Clock clock;

    JdbcAlerts(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public Raised raise(AlertIntegrations.Target target, IncomingAlert incoming, @Nullable UserId responder) {
        record Upserted(UUID id, boolean created) {}
        Upserted upserted = jdbc.sql("""
                        INSERT INTO alerts (service_id, integration_id, alias, message, description, priority, responder_id)
                        VALUES (:itService, :integration, :alias, :message, :description, :priority, :responder)
                        ON CONFLICT (integration_id, alias) WHERE status <> 'CLOSED'
                        DO UPDATE SET occurrences = alerts.occurrences + 1, last_occurred_at = :now
                        RETURNING id, xmax = 0 AS created
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("itService", target.itService().value())
                .param("integration", target.integration().value())
                .param("alias", incoming.alias().orElse(null))
                .param("message", incoming.message())
                .param("description", incoming.description())
                .param("priority", incoming.priority().name())
                .param("responder", responder == null ? null : responder.value())
                .query((rs, rowNum) -> new Upserted(rs.getObject("id", UUID.class), rs.getBoolean("created")))
                .single();
        return new Raised(find(new AlertId(upserted.id())).orElseThrow(), upserted.created());
    }

    @Override
    public Optional<Alert> closeFromSource(AlertIntegrationId integration, String alias) {
        return jdbc.sql("""
                        UPDATE alerts SET status = 'CLOSED', closed_at = :now
                        WHERE integration_id = :integration AND alias = :alias AND status <> 'CLOSED'
                        RETURNING id
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("integration", integration.value())
                .param("alias", alias)
                .query(UUID.class)
                .optional()
                .flatMap(id -> find(new AlertId(id)));
    }

    @Override
    public List<Alert> findByItService(ItServiceId itService, AlertStatus status, int limit) {
        return jdbc.sql(SELECT + """
                        WHERE a.service_id = :itService AND a.status = :status
                        ORDER BY a.last_occurred_at DESC, a.id DESC
                        LIMIT :limit
                        """)
                .param("itService", itService.value())
                .param("status", status.name())
                .param("limit", limit)
                .query(JdbcAlerts::alert)
                .list();
    }

    @Override
    public Optional<Alert> find(AlertId id) {
        return jdbc.sql(SELECT + "WHERE a.id = :id")
                .param("id", id.value())
                .query(JdbcAlerts::alert)
                .optional();
    }

    @Override
    public boolean acknowledge(AlertId id, UserId by) {
        return jdbc.sql("""
                        UPDATE alerts SET status = 'ACKNOWLEDGED', acknowledged_by = :by, acknowledged_at = :now
                        WHERE id = :id AND status = 'OPEN'
                        """)
                        .param("now", OffsetDateTime.now(clock))
                        .param("id", id.value())
                        .param("by", by.value())
                        .update()
                == 1;
    }

    @Override
    public boolean close(AlertId id, UserId by) {
        return jdbc.sql("""
                        UPDATE alerts SET status = 'CLOSED', closed_by = :by, closed_at = :now
                        WHERE id = :id AND status <> 'CLOSED'
                        """)
                        .param("now", OffsetDateTime.now(clock))
                        .param("id", id.value())
                        .param("by", by.value())
                        .update()
                == 1;
    }

    @Override
    public List<DueEscalation> claimDueEscalations(Instant now) {
        return jdbc.sql("""
                        WITH claimed AS (
                            INSERT INTO alert_escalations (alert_id, position)
                            SELECT a.id, s.position
                            FROM alerts a
                            JOIN services owner ON owner.id = a.service_id
                            JOIN escalation_steps s ON s.department_id = owner.department_id
                            WHERE a.status = 'OPEN'
                              AND a.created_at + make_interval(mins => s.after_minutes) <= :now
                            ON CONFLICT DO NOTHING
                            RETURNING alert_id, position
                        )
                        SELECT c.alert_id, p.key, c.position, s.after_minutes, s.target, s.user_id
                        FROM claimed c
                        JOIN alerts a ON a.id = c.alert_id
                        JOIN services p ON p.id = a.service_id
                        JOIN escalation_steps s ON s.department_id = p.department_id AND s.position = c.position
                        ORDER BY a.created_at, c.position
                        """)
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .query((rs, rowNum) -> new DueEscalation(
                        new AlertId(rs.getObject("alert_id", UUID.class)),
                        new ItServiceKey(rs.getString("key")),
                        rs.getInt("position"),
                        new EscalationStep(
                                rs.getInt("after_minutes"),
                                EscalationTarget.valueOf(rs.getString("target")),
                                userId(rs, "user_id"))))
                .list();
    }

    @Override
    public boolean linkRequest(AlertId id, RequestId request) {
        return jdbc.sql("UPDATE alerts SET request_id = :request WHERE id = :id AND request_id IS NULL")
                        .param("id", id.value())
                        .param("request", request.value())
                        .update()
                == 1;
    }

    private static Alert alert(ResultSet rs, int rowNum) throws SQLException {
        ItServiceKey itService = new ItServiceKey(rs.getString("service_key"));
        Integer requestNumber = rs.getObject("request_number", Integer.class);
        return new Alert(
                new AlertId(rs.getObject("id", UUID.class)),
                itService,
                rs.getString("alias"),
                rs.getString("message"),
                rs.getString("description"),
                Priority.valueOf(rs.getString("priority")),
                AlertStatus.valueOf(rs.getString("status")),
                rs.getInt("occurrences"),
                instant(rs, "created_at"),
                instant(rs, "last_occurred_at"),
                userId(rs, "responder_id"),
                userId(rs, "acknowledged_by"),
                nullableInstant(rs, "acknowledged_at"),
                userId(rs, "closed_by"),
                nullableInstant(rs, "closed_at"),
                requestNumber == null ? null : new RequestKey(itService, requestNumber),
                rs.getInt("escalations"));
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, OffsetDateTime.class).toInstant();
    }

    private static @Nullable Instant nullableInstant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static @Nullable UserId userId(ResultSet rs, String column) throws SQLException {
        UUID value = rs.getObject(column, UUID.class);
        return value == null ? null : new UserId(value);
    }
}
