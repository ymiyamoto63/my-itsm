package com.example.backend.alert.infrastructure;

import com.example.backend.alert.application.AlertIntegrations;
import com.example.backend.alert.domain.AlertIntegration;
import com.example.backend.alert.domain.AlertIntegrationId;
import com.example.backend.identity.domain.SecretToken;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.tenant.domain.ServiceAccountId;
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

    private static final String COLUMNS = "id, name, target_service_account_id, created_at, last_received_at";

    private final JdbcClient jdbc;

    JdbcAlertIntegrations(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<AlertIntegration> findByProject(ProjectId project) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM alert_integrations WHERE project_id = :project ORDER BY id")
                .param("project", project.value())
                .query(JdbcAlertIntegrations::integration)
                .list();
    }

    @Override
    public AlertIntegration insert(
            ProjectId project, String name, ServiceAccountId serviceAccount, SecretToken secret) {
        return jdbc.sql("""
                        INSERT INTO alert_integrations (project_id, name, target_service_account_id, token_hash)
                        VALUES (:project, :name, :serviceAccount, :hash)
                        RETURNING\s""" + COLUMNS)
                .param("project", project.value())
                .param("name", name)
                .param("serviceAccount", serviceAccount.value())
                .param("hash", secret.hash())
                .query(JdbcAlertIntegrations::integration)
                .single();
    }

    @Override
    public Optional<AlertIntegration> delete(ProjectId project, AlertIntegrationId id) {
        return jdbc.sql("DELETE FROM alert_integrations WHERE id = :id AND project_id = :project RETURNING " + COLUMNS)
                .param("id", id.value())
                .param("project", project.value())
                .query(JdbcAlertIntegrations::integration)
                .optional();
    }

    @Override
    public Optional<Target> receive(SecretToken presented) {
        return jdbc.sql("""
                        UPDATE alert_integrations i SET last_received_at = now()
                        FROM service_projects p
                        WHERE i.token_hash = :hash AND p.id = i.project_id
                        RETURNING i.id, p.id AS project_id, p.key, i.target_service_account_id
                        """)
                .param("hash", presented.hash())
                .query((rs, rowNum) -> new Target(
                        new AlertIntegrationId(rs.getObject("id", UUID.class)),
                        new ProjectId(rs.getObject("project_id", UUID.class)),
                        new ProjectKey(rs.getString("key")),
                        new ServiceAccountId(rs.getObject("target_service_account_id", UUID.class))))
                .optional();
    }

    private static AlertIntegration integration(ResultSet rs, int rowNum) throws SQLException {
        OffsetDateTime lastReceived = rs.getObject("last_received_at", OffsetDateTime.class);
        return new AlertIntegration(
                new AlertIntegrationId(rs.getObject("id", UUID.class)),
                rs.getString("name"),
                new ServiceAccountId(rs.getObject("target_service_account_id", UUID.class)),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                lastReceived == null ? null : lastReceived.toInstant());
    }
}
