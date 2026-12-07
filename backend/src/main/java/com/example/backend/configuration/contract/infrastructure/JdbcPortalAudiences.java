package com.example.backend.configuration.contract.infrastructure;

import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.application.PortalAudiences;
import com.example.backend.platform.itservice.domain.CustomerReach;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.OrganizationId;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcPortalAudiences implements PortalAudiences {

    private static final String EFFECTIVE =
            """
            c.starts_on <= (:now AT TIME ZONE coalesce(cal.time_zone, '{standardZone}'))::date
            AND (c.ends_on IS NULL OR c.ends_on >= (:now AT TIME ZONE coalesce(cal.time_zone, '{standardZone}'))::date)
            """.replace("{standardZone}", BusinessCalendar.standard().zone().getId());

    private static final String CONTRACTED = """
            WITH contracted AS (
                SELECT c.service_id AS service_id, o.id AS organization_id, c.ends_on AS ends_on
                FROM contracts c
                LEFT JOIN services zoned ON zoned.id = c.service_id
                LEFT JOIN department_calendars cal ON cal.department_id = zoned.department_id
                JOIN organizations o ON o.id = c.organization_id OR o.company_id = c.company_id
                WHERE
""" + EFFECTIVE + """
            )
            """;

    private static final String HANDLED = """
            , handled AS (
                SELECT p.id FROM services p WHERE p.id = ANY(:handled)
            )
            """;

    private final JdbcClient jdbc;
    private final ItServices itServices;
    private final Clock clock;

    JdbcPortalAudiences(JdbcClient jdbc, ItServices itServices, Clock clock) {
        this.jdbc = jdbc;
        this.itServices = itServices;
        this.clock = clock;
    }

    @Override
    public Set<ItServiceId> admitting(UserId customer) {
        Set<ItServiceId> admitted = new HashSet<>(itServices.openToEveryone());
        admitted.addAll(jdbc.sql(CONTRACTED + """
                        SELECT c.service_id FROM contracted c
                        JOIN organization_members m ON m.organization_id = c.organization_id
                        WHERE m.user_id = :customer
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("customer", customer.value())
                .query((rs, rowNum) -> new ItServiceId(rs.getObject("service_id", UUID.class)))
                .list());
        return Set.copyOf(admitted);
    }

    @Override
    public Map<ItServiceId, Optional<LocalDate>> admittedUntil(UserId customer) {
        Map<ItServiceId, Optional<LocalDate>> admitted = new HashMap<>();
        itServices.openToEveryone().forEach(itService -> admitted.put(itService, Optional.empty()));
        jdbc.sql(CONTRACTED + """
                        SELECT c.service_id, bool_or(c.ends_on IS NULL) AS open_ended, max(c.ends_on) AS ends_on
                        FROM contracted c
                        JOIN organization_members m ON m.organization_id = c.organization_id
                        WHERE m.user_id = :customer
                        GROUP BY c.service_id
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("customer", customer.value())
                .query((rs, rowNum) -> Map.entry(
                        new ItServiceId(rs.getObject("service_id", UUID.class)),
                        rs.getBoolean("open_ended")
                                ? Optional.<LocalDate>empty()
                                : Optional.of(rs.getObject("ends_on", LocalDate.class))))
                .list()
                .forEach(entry -> admitted.putIfAbsent(entry.getKey(), entry.getValue()));
        return Map.copyOf(admitted);
    }

    @Override
    public Set<UserId> customersOf(ItServiceId itService) {
        String customers = itServices.openToEveryone().contains(itService)
                ? "SELECT u.id FROM users u WHERE u.role = 'CUSTOMER' AND u.deactivated_at IS NULL"
                : CONTRACTED + """
                        SELECT DISTINCT u.id FROM contracted c
                        JOIN organization_members m ON m.organization_id = c.organization_id
                        JOIN users u ON u.id = m.user_id
                        WHERE c.service_id = :itService AND u.role = 'CUSTOMER' AND u.deactivated_at IS NULL
                        """;
        return Set.copyOf(jdbc.sql(customers)
                .param("now", OffsetDateTime.now(clock))
                .param("itService", itService.value())
                .query((rs, rowNum) -> new UserId(rs.getObject("id", UUID.class)))
                .list());
    }

    @Override
    public boolean admitsOrganization(ItServiceId itService, OrganizationId organization) {
        return itServices.openToEveryone().contains(itService)
                || jdbc.sql(CONTRACTED + """
                                SELECT EXISTS (
                                    SELECT 1 FROM contracted c
                                    WHERE c.service_id = :itService AND c.organization_id = :organization
                                )
                                """)
                        .param("now", OffsetDateTime.now(clock))
                        .param("itService", itService.value())
                        .param("organization", organization.value())
                        .query(Boolean.class)
                        .single();
    }

    @Override
    public boolean admitsCompany(ItServiceId itService, CustomerCompanyId company) {
        return itServices.openToEveryone().contains(itService)
                || jdbc.sql("""
                                SELECT EXISTS (
                                    SELECT 1 FROM contracts c
                                    LEFT JOIN services zoned ON zoned.id = c.service_id
                                    LEFT JOIN department_calendars cal ON cal.department_id = zoned.department_id
                                    WHERE c.service_id = :itService AND c.company_id = :company AND
""" + EFFECTIVE + """
                                )
                                """)
                        .param("now", OffsetDateTime.now(clock))
                        .param("itService", itService.value())
                        .param("company", company.value())
                        .query(Boolean.class)
                        .single();
    }

    @Override
    public CustomerReach reachOf(Set<ItServiceId> handled) {
        if (itServices.openToEveryone().stream().anyMatch(handled::contains)) {
            return CustomerReach.EVERYONE;
        }
        List<OrganizationId> organizations = jdbc.sql(CONTRACTED + HANDLED + """
                        SELECT DISTINCT c.organization_id FROM contracted c JOIN handled h ON h.id = c.service_id
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("handled", handled.stream().map(ItServiceId::value).toArray(UUID[]::new))
                .query((rs, rowNum) -> new OrganizationId(rs.getObject("organization_id", UUID.class)))
                .list();
        List<UserId> customers = jdbc.sql(CONTRACTED + HANDLED + """
                        SELECT DISTINCT m.user_id FROM contracted c
                        JOIN handled h ON h.id = c.service_id
                        JOIN organization_members m ON m.organization_id = c.organization_id
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("handled", handled.stream().map(ItServiceId::value).toArray(UUID[]::new))
                .query((rs, rowNum) -> new UserId(rs.getObject("user_id", UUID.class)))
                .list();
        return new CustomerReach(false, new HashSet<>(customers), new HashSet<>(organizations));
    }

    @Override
    public Set<RequestTypeId> withheldFrom(UserId customer, ItServiceId itService) {
        if (itServices.openToEveryone().contains(itService)) {
            return Set.of();
        }
        return Set.copyOf(jdbc.sql("""
                        SELECT ro.request_type_id
                        FROM request_type_options ro
                        JOIN request_types t ON t.id = ro.request_type_id
                        LEFT JOIN services zoned ON zoned.id = t.service_id
                        LEFT JOIN department_calendars cal ON cal.department_id = zoned.department_id
                        WHERE t.service_id = :itService
                          AND NOT EXISTS (
                              SELECT 1 FROM contracts c
                              JOIN organizations o ON o.id = c.organization_id OR o.company_id = c.company_id
                              JOIN organization_members m ON m.organization_id = o.id AND m.user_id = :customer
                              WHERE c.service_id = t.service_id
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
                .param("now", OffsetDateTime.now(clock))
                .param("customer", customer.value())
                .param("itService", itService.value())
                .query((rs, rowNum) -> new RequestTypeId(rs.getObject("request_type_id", UUID.class)))
                .list());
    }
}
