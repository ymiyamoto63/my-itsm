package com.example.backend.configuration.contract.infrastructure;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.supportdesk.application.PortalAudiences;
import com.example.backend.platform.supportdesk.application.SupportDesks;
import com.example.backend.platform.supportdesk.domain.CustomerReach;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcPortalAudiences implements PortalAudiences {

    private static final String EFFECTIVE = """
            c.starts_on <= (now() AT TIME ZONE coalesce(cal.time_zone, 'Asia/Tokyo'))::date
            AND (c.ends_on IS NULL OR c.ends_on >= (now() AT TIME ZONE coalesce(cal.time_zone, 'Asia/Tokyo'))::date)
            """;

    private static final String CONTRACTED = """
            WITH contracted AS (
                SELECT c.service_id AS support_desk_id, o.id AS organization_id
                FROM contracts c
                LEFT JOIN support_desk_calendars cal ON cal.support_desk_id = c.service_id
                JOIN organizations o ON o.id = c.organization_id OR o.company_id = c.company_id
                WHERE
""" + EFFECTIVE + """
            )
            """;

    private static final String HANDLED = """
            , handled AS (
                SELECT p.id FROM support_desks p WHERE p.id = ANY(:handled)
            )
            """;

    private final JdbcClient jdbc;
    private final SupportDesks supportDesks;

    JdbcPortalAudiences(JdbcClient jdbc, SupportDesks supportDesks) {
        this.jdbc = jdbc;
        this.supportDesks = supportDesks;
    }

    @Override
    public Set<SupportDeskId> admitting(UserId customer) {
        Set<SupportDeskId> admitted = new HashSet<>(supportDesks.openToEveryone());
        admitted.addAll(jdbc.sql(CONTRACTED + """
                        SELECT c.support_desk_id FROM contracted c
                        JOIN organization_members m ON m.organization_id = c.organization_id
                        WHERE m.user_id = :customer
                        """)
                .param("customer", customer.value())
                .query((rs, rowNum) -> new SupportDeskId(rs.getObject("support_desk_id", UUID.class)))
                .list());
        return Set.copyOf(admitted);
    }

    @Override
    public boolean admitsOrganization(SupportDeskId supportDesk, OrganizationId organization) {
        return supportDesks.openToEveryone().contains(supportDesk)
                || jdbc.sql(CONTRACTED + """
                                SELECT EXISTS (
                                    SELECT 1 FROM contracted c
                                    WHERE c.support_desk_id = :supportDesk AND c.organization_id = :organization
                                )
                                """)
                        .param("supportDesk", supportDesk.value())
                        .param("organization", organization.value())
                        .query(Boolean.class)
                        .single();
    }

    @Override
    public boolean admitsCompany(SupportDeskId supportDesk, CustomerCompanyId company) {
        return supportDesks.openToEveryone().contains(supportDesk)
                || jdbc.sql("""
                                SELECT EXISTS (
                                    SELECT 1 FROM contracts c
                                    LEFT JOIN support_desk_calendars cal ON cal.support_desk_id = c.service_id
                                    WHERE c.service_id = :supportDesk AND c.company_id = :company AND
""" + EFFECTIVE + """
                                )
                                """)
                        .param("supportDesk", supportDesk.value())
                        .param("company", company.value())
                        .query(Boolean.class)
                        .single();
    }

    @Override
    public CustomerReach reachOf(Set<SupportDeskId> handled) {
        if (supportDesks.openToEveryone().stream().anyMatch(handled::contains)) {
            return CustomerReach.EVERYONE;
        }
        List<OrganizationId> organizations = jdbc.sql(CONTRACTED + HANDLED + """
                        SELECT DISTINCT c.organization_id FROM contracted c JOIN handled h ON h.id = c.support_desk_id
                        """)
                .param("handled", handled.stream().map(SupportDeskId::value).toArray(UUID[]::new))
                .query((rs, rowNum) -> new OrganizationId(rs.getObject("organization_id", UUID.class)))
                .list();
        List<UserId> customers = jdbc.sql(CONTRACTED + HANDLED + """
                        SELECT DISTINCT m.user_id FROM contracted c
                        JOIN handled h ON h.id = c.support_desk_id
                        JOIN organization_members m ON m.organization_id = c.organization_id
                        """)
                .param("handled", handled.stream().map(SupportDeskId::value).toArray(UUID[]::new))
                .query((rs, rowNum) -> new UserId(rs.getObject("user_id", UUID.class)))
                .list();
        return new CustomerReach(false, new HashSet<>(customers), new HashSet<>(organizations));
    }

    @Override
    public Set<RequestTypeId> withheldFrom(UserId customer, SupportDeskId supportDesk) {
        if (supportDesks.openToEveryone().contains(supportDesk)) {
            return Set.of();
        }
        return Set.copyOf(jdbc.sql("""
                        SELECT ro.request_type_id
                        FROM request_type_options ro
                        JOIN request_types t ON t.id = ro.request_type_id
                        LEFT JOIN support_desk_calendars cal ON cal.support_desk_id = t.support_desk_id
                        WHERE t.support_desk_id = :supportDesk
                          AND NOT EXISTS (
                              SELECT 1 FROM contracts c
                              JOIN organizations o ON o.id = c.organization_id OR o.company_id = c.company_id
                              JOIN organization_members m ON m.organization_id = o.id AND m.user_id = :customer
                              WHERE c.service_id = t.support_desk_id
                                AND
""" + EFFECTIVE + """
                                AND (EXISTS (
                                         SELECT 1 FROM contract_options co
                                         WHERE co.contract_id = c.id AND co.option_id = ro.option_id
                                     )
                                     OR EXISTS (
                                         SELECT 1 FROM service_plan_options po
                                         WHERE po.plan_id = c.plan_id AND po.option_id = ro.option_id
                                     ))
                          )
                        """)
                .param("customer", customer.value())
                .param("supportDesk", supportDesk.value())
                .query((rs, rowNum) -> new RequestTypeId(rs.getObject("request_type_id", UUID.class)))
                .list());
    }
}
