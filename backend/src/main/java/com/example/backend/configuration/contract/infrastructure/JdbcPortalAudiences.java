package com.example.backend.configuration.contract.infrastructure;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.project.application.PortalAudiences;
import com.example.backend.platform.project.domain.CustomerReach;
import com.example.backend.platform.project.domain.PortalAccess;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.RequestTypeId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcPortalAudiences implements PortalAudiences {

    private static final String CONTRACTED = """
            WITH contracted AS (
                SELECT p.id AS project_id, o.id AS organization_id
                FROM contracts c
                JOIN services s ON s.id = c.service_id
                JOIN service_projects p ON p.id = s.help_desk_id AND p.portal_access = 'CONTRACTED'
                LEFT JOIN project_calendars cal ON cal.project_id = p.id
                JOIN organizations o ON o.id = c.organization_id OR o.company_id = c.company_id
                WHERE c.starts_on <= (now() AT TIME ZONE coalesce(cal.time_zone, 'Asia/Tokyo'))::date
                  AND (c.ends_on IS NULL
                       OR c.ends_on >= (now() AT TIME ZONE coalesce(cal.time_zone, 'Asia/Tokyo'))::date)
            )
            """;

    private static final String HANDLED = """
            , handled AS (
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
    public PortalAccess find(ProjectId project) {
        return jdbc.sql("SELECT portal_access FROM service_projects WHERE id = :project")
                .param("project", project.value())
                .query((rs, rowNum) -> PortalAccess.valueOf(rs.getString("portal_access")))
                .single();
    }

    @Override
    public void save(ProjectId project, PortalAccess access) {
        jdbc.sql("UPDATE service_projects SET portal_access = :access WHERE id = :project")
                .param("access", access.name())
                .param("project", project.value())
                .update();
    }

    @Override
    public Set<ProjectId> admitting(UserId customer) {
        return Set.copyOf(jdbc.sql(CONTRACTED + """
                        SELECT p.id FROM service_projects p WHERE p.portal_access = 'EVERYONE'
                        UNION
                        SELECT c.project_id FROM contracted c
                        JOIN organization_members m ON m.organization_id = c.organization_id
                        WHERE m.user_id = :customer
                        """)
                .param("customer", customer.value())
                .query((rs, rowNum) -> new ProjectId(rs.getObject("id", UUID.class)))
                .list());
    }

    @Override
    public boolean admitsOrganization(ProjectId project, OrganizationId organization) {
        return jdbc.sql(CONTRACTED + """
                        SELECT EXISTS (
                            SELECT 1 FROM service_projects p WHERE p.id = :project AND p.portal_access = 'EVERYONE'
                        ) OR EXISTS (
                            SELECT 1 FROM contracted c WHERE c.project_id = :project AND c.organization_id = :organization
                        )
                        """)
                .param("project", project.value())
                .param("organization", organization.value())
                .query(Boolean.class)
                .single();
    }

    @Override
    public boolean admitsCompany(ProjectId project, CustomerCompanyId company) {
        return jdbc.sql("""
                        SELECT p.portal_access = 'EVERYONE' OR EXISTS (
                            SELECT 1 FROM contracts c
                            JOIN services s ON s.id = c.service_id AND s.help_desk_id = p.id
                            WHERE c.company_id = :company
                              AND c.starts_on <= (now() AT TIME ZONE coalesce(cal.time_zone, 'Asia/Tokyo'))::date
                              AND (c.ends_on IS NULL
                                   OR c.ends_on >= (now() AT TIME ZONE coalesce(cal.time_zone, 'Asia/Tokyo'))::date)
                        )
                        FROM service_projects p
                        LEFT JOIN project_calendars cal ON cal.project_id = p.id
                        WHERE p.id = :project
                        """)
                .param("project", project.value())
                .param("company", company.value())
                .query(Boolean.class)
                .single();
    }

    @Override
    public CustomerReach reachOf(UserId agent) {
        boolean everyone = jdbc.sql(
                        CONTRACTED + HANDLED + "SELECT EXISTS (SELECT 1 FROM handled WHERE portal_access = 'EVERYONE')")
                .param("agent", agent.value())
                .query(Boolean.class)
                .single();
        if (everyone) {
            return CustomerReach.EVERYONE;
        }
        List<OrganizationId> organizations = jdbc.sql(CONTRACTED + HANDLED + """
                        SELECT DISTINCT c.organization_id FROM contracted c JOIN handled h ON h.id = c.project_id
                        """)
                .param("agent", agent.value())
                .query((rs, rowNum) -> new OrganizationId(rs.getObject("organization_id", UUID.class)))
                .list();
        List<UserId> customers = jdbc.sql(CONTRACTED + HANDLED + """
                        SELECT DISTINCT m.user_id FROM contracted c
                        JOIN handled h ON h.id = c.project_id
                        JOIN organization_members m ON m.organization_id = c.organization_id
                        """)
                .param("agent", agent.value())
                .query((rs, rowNum) -> new UserId(rs.getObject("user_id", UUID.class)))
                .list();
        return new CustomerReach(false, new HashSet<>(customers), new HashSet<>(organizations));
    }

    @Override
    public Set<RequestTypeId> withheldFrom(UserId customer, ProjectId project) {
        return Set.copyOf(jdbc.sql("""
                        SELECT ts.request_type_id
                        FROM request_type_services ts
                        JOIN request_types t ON t.id = ts.request_type_id
                        JOIN service_projects p ON p.id = t.project_id AND p.portal_access = 'CONTRACTED'
                        LEFT JOIN project_calendars cal ON cal.project_id = p.id
                        WHERE p.id = :project
                          AND NOT EXISTS (
                              SELECT 1 FROM contracts c
                              JOIN organizations o ON o.id = c.organization_id OR o.company_id = c.company_id
                              JOIN organization_members m ON m.organization_id = o.id AND m.user_id = :customer
                              WHERE c.service_id = ts.service_id
                                AND c.starts_on <= (now() AT TIME ZONE coalesce(cal.time_zone, 'Asia/Tokyo'))::date
                                AND (c.ends_on IS NULL
                                     OR c.ends_on >= (now() AT TIME ZONE coalesce(cal.time_zone, 'Asia/Tokyo'))::date)
                                AND (ts.option_id IS NULL
                                     OR EXISTS (
                                         SELECT 1 FROM contract_options co
                                         WHERE co.contract_id = c.id AND co.option_id = ts.option_id
                                     )
                                     OR EXISTS (
                                         SELECT 1 FROM service_plan_options po
                                         WHERE po.plan_id = c.plan_id AND po.option_id = ts.option_id
                                     ))
                          )
                        """)
                .param("customer", customer.value())
                .param("project", project.value())
                .query((rs, rowNum) -> new RequestTypeId(rs.getObject("request_type_id", UUID.class)))
                .list());
    }
}
