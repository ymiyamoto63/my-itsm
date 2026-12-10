package com.example.backend.analytics.audit.infrastructure;

import com.example.backend.analytics.audit.application.AuditLog;
import com.example.backend.analytics.audit.domain.AuditAction;
import com.example.backend.analytics.audit.domain.AuditEntry;
import com.example.backend.analytics.audit.domain.AuditEntryId;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.SettingChange;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
class JdbcAuditLog implements AuditLog {

    private static final TypeReference<List<SettingChange>> CHANGES = new TypeReference<>() {};

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcAuditLog(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public void record(User actor, AuditAction action, String subject, List<SettingChange> changes) {
        jdbc.sql("""
                        INSERT INTO audit_entries (actor_id, action, subject, changes)
                        VALUES (:actor, :action, :subject, CAST(:changes AS jsonb))
                        """)
                .param("actor", actor.id().value())
                .param("action", action.name())
                .param("subject", subject)
                .param("changes", json.writeValueAsString(changes))
                .update();
    }

    @Override
    public List<AuditEntry> find(Collection<AuditAction> actions, @Nullable AuditEntryId before, int limit) {
        return jdbc.sql("""
                        SELECT e.id, e.occurred_at, e.action, e.subject, e.changes,
                               e.actor_id, u.email, u.display_name, u.role
                        FROM audit_entries e
                        JOIN users u ON u.id = e.actor_id
                        WHERE e.action = ANY(:actions)
                          AND (CAST(:before AS uuid) IS NULL OR e.id < :before)
                        ORDER BY e.id DESC
                        LIMIT :limit
                        """)
                .param("actions", actions.stream().map(AuditAction::name).toArray(String[]::new))
                .param("before", before == null ? null : before.value())
                .param("limit", limit)
                .query(this::entry)
                .list();
    }

    private AuditEntry entry(ResultSet rs, int rowNum) throws SQLException {
        return new AuditEntry(
                new AuditEntryId(rs.getObject("id", UUID.class)),
                rs.getObject("occurred_at", OffsetDateTime.class).toInstant(),
                new User(
                        new UserId(rs.getObject("actor_id", UUID.class)),
                        new EmailAddress(rs.getString("email")),
                        rs.getString("display_name"),
                        Role.valueOf(rs.getString("role"))),
                AuditAction.valueOf(rs.getString("action")),
                rs.getString("subject"),
                json.readValue(rs.getString("changes"), CHANGES));
    }
}
