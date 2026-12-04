package com.example.backend.platform.project.infrastructure;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.project.application.PortalAudiences;
import com.example.backend.platform.project.domain.CustomerReach;
import com.example.backend.platform.project.domain.PortalAccess;
import com.example.backend.platform.project.domain.PortalAudience;
import com.example.backend.platform.project.domain.ProjectId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcPortalAudiences implements PortalAudiences {

    private static final String HANDLED = """
            WITH handled AS (
                SELECT p.id, p.portal_access FROM service_projects p
                WHERE p.agent_access = 'ALL_AGENTS'
                   OR EXISTS (SELECT 1 FROM project_agents a WHERE a.project_id = p.id AND a.user_id = :agent)
            )
            """;

    private final JdbcClient jdbc;

    JdbcPortalAudiences(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public PortalAudience find(ProjectId project) {
        PortalAccess access = jdbc.sql("SELECT portal_access FROM service_projects WHERE id = :project")
                .param("project", project.value())
                .query((rs, rowNum) -> PortalAccess.valueOf(rs.getString("portal_access")))
                .single();
        List<UserId> customers = jdbc.sql("SELECT user_id FROM project_portal_customers WHERE project_id = :project")
                .param("project", project.value())
                .query((rs, rowNum) -> new UserId(rs.getObject("user_id", UUID.class)))
                .list();
        List<OrganizationId> organizations = jdbc.sql(
                        "SELECT organization_id FROM project_portal_organizations WHERE project_id = :project")
                .param("project", project.value())
                .query((rs, rowNum) -> new OrganizationId(rs.getObject("organization_id", UUID.class)))
                .list();
        return new PortalAudience(access, new HashSet<>(customers), new HashSet<>(organizations));
    }

    @Override
    public void save(ProjectId project, PortalAudience audience) {
        jdbc.sql("UPDATE service_projects SET portal_access = :access WHERE id = :project")
                .param("access", audience.access().name())
                .param("project", project.value())
                .update();
        jdbc.sql("DELETE FROM project_portal_customers WHERE project_id = :project")
                .param("project", project.value())
                .update();
        jdbc.sql("DELETE FROM project_portal_organizations WHERE project_id = :project")
                .param("project", project.value())
                .update();
        for (UserId customer : audience.customers()) {
            jdbc.sql("INSERT INTO project_portal_customers (project_id, user_id) VALUES (:project, :customer)")
                    .param("project", project.value())
                    .param("customer", customer.value())
                    .update();
        }
        for (OrganizationId organization : audience.organizations()) {
            jdbc.sql("""
                            INSERT INTO project_portal_organizations (project_id, organization_id)
                            VALUES (:project, :organization)
                            """)
                    .param("project", project.value())
                    .param("organization", organization.value())
                    .update();
        }
    }

    @Override
    public Set<ProjectId> admitting(UserId customer) {
        return Set.copyOf(jdbc.sql("""
                        SELECT p.id FROM service_projects p
                        WHERE p.portal_access = 'EVERYONE'
                           OR EXISTS (SELECT 1 FROM project_portal_customers c
                                      WHERE c.project_id = p.id AND c.user_id = :customer)
                           OR EXISTS (SELECT 1 FROM project_portal_organizations o
                                      JOIN organization_members m ON m.organization_id = o.organization_id
                                      WHERE o.project_id = p.id AND m.user_id = :customer)
                        """)
                .param("customer", customer.value())
                .query((rs, rowNum) -> new ProjectId(rs.getObject("id", UUID.class)))
                .list());
    }

    @Override
    public CustomerReach reachOf(UserId agent) {
        boolean everyone = jdbc.sql(HANDLED + "SELECT EXISTS (SELECT 1 FROM handled WHERE portal_access = 'EVERYONE')")
                .param("agent", agent.value())
                .query(Boolean.class)
                .single();
        if (everyone) {
            return CustomerReach.EVERYONE;
        }
        List<UserId> customers = jdbc.sql(HANDLED + """
                        SELECT c.user_id FROM project_portal_customers c JOIN handled h ON h.id = c.project_id
                        UNION
                        SELECT m.user_id FROM project_portal_organizations o
                        JOIN handled h ON h.id = o.project_id
                        JOIN organization_members m ON m.organization_id = o.organization_id
                        """)
                .param("agent", agent.value())
                .query((rs, rowNum) -> new UserId(rs.getObject("user_id", UUID.class)))
                .list();
        List<OrganizationId> organizations = jdbc.sql(HANDLED + """
                        SELECT o.organization_id FROM project_portal_organizations o
                        JOIN handled h ON h.id = o.project_id
                        """)
                .param("agent", agent.value())
                .query((rs, rowNum) -> new OrganizationId(rs.getObject("organization_id", UUID.class)))
                .list();
        return new CustomerReach(false, new HashSet<>(customers), new HashSet<>(organizations));
    }
}
