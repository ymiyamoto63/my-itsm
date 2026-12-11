package com.example.backend.configuration.contract.infrastructure;

import com.example.backend.configuration.contract.application.Contracts;
import com.example.backend.configuration.contract.domain.Contract;
import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.configuration.contract.domain.ContractOption;
import com.example.backend.configuration.contract.domain.ContractPeriod;
import com.example.backend.configuration.contract.domain.ContractPlan;
import com.example.backend.configuration.contract.domain.ContractTerms;
import com.example.backend.configuration.servicecatalog.domain.AvailabilityTarget;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.shared.domain.ConflictException;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcContracts implements Contracts {

    private static final String STANDARD_ZONE =
            BusinessCalendar.standard().zone().getId();

    private static final String SELECT = """
            SELECT c.id, c.service_id, s.name AS service_name, c.starts_on, c.ends_on,
                   p.id AS plan_id, p.name AS plan_name, p.description AS plan_description,
                   p.availability_target AS plan_availability_target,
                   CASE WHEN c.company_id IS NULL THEN 'ORGANIZATION' ELSE 'COMPANY' END AS party_kind,
                   coalesce(c.company_id, c.organization_id) AS party_id,
                   coalesce(company.name, organization.name) AS party_name
            FROM contracts c
            JOIN services s ON s.id = c.service_id
            JOIN service_plans p ON p.id = c.plan_id
            LEFT JOIN customer_companies company ON company.id = c.company_id
            LEFT JOIN organizations organization ON organization.id = c.organization_id
            """;

    private static final String ORDER = " ORDER BY party_kind, lower(coalesce(company.name, organization.name)),"
            + " lower(s.name), c.starts_on DESC";

    private final JdbcClient jdbc;
    private final Clock clock;

    JdbcContracts(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public List<Contract> findByCompany(CustomerCompanyId company) {
        return withOptions(
                jdbc.sql(SELECT + " WHERE c.company_id = :company OR organization.company_id = :company" + ORDER)
                        .param("company", company.value())
                        .query(JdbcContracts::contract)
                        .list());
    }

    @Override
    public List<CustomerCompanyId> companiesWhoseContractsAllEndedBefore(LocalDate day) {
        return jdbc.sql("""
                        SELECT coalesce(c.company_id, organization.company_id) AS company_id
                        FROM contracts c
                        LEFT JOIN organizations organization ON organization.id = c.organization_id
                        GROUP BY coalesce(c.company_id, organization.company_id)
                        HAVING bool_and(c.ends_on IS NOT NULL) AND max(c.ends_on) < :day
                        ORDER BY 1
                        """)
                .param("day", day)
                .query((rs, row) -> new CustomerCompanyId(rs.getObject("company_id", UUID.class)))
                .list();
    }

    @Override
    public List<Contract> findByService(ItServiceId service) {
        return withOptions(jdbc.sql(SELECT + " WHERE c.service_id = :service" + ORDER)
                .param("service", service.value())
                .query(JdbcContracts::contract)
                .list());
    }

    private static final String APPLYING = """
             EXISTS (
                SELECT 1 FROM organization_members m
                JOIN organizations o ON o.id = m.organization_id
                WHERE m.user_id = :customer
                  AND (o.id = c.organization_id OR o.company_id = c.company_id)
            )""";

    @Override
    public List<Contract> findApplyingTo(UserId customer, ItServiceId service) {
        return withOptions(jdbc.sql(SELECT + " WHERE c.service_id = :service AND" + APPLYING + ORDER)
                .param("service", service.value())
                .param("customer", customer.value())
                .query(JdbcContracts::contract)
                .list());
    }

    @Override
    public Optional<ContractId> findGoverning(UserId customer, ItServiceId service) {
        return jdbc.sql("""
                        SELECT c.id
                        FROM contracts c
                        JOIN service_plans p ON p.id = c.plan_id
                        JOIN services s ON s.id = c.service_id
                        LEFT JOIN department_calendars cal ON cal.department_id = s.department_id
                        WHERE c.service_id = :service
                          AND c.starts_on <= (:now AT TIME ZONE coalesce(cal.time_zone, '{standardZone}'))::date
                          AND (c.ends_on IS NULL
                               OR c.ends_on >= (:now AT TIME ZONE coalesce(cal.time_zone, '{standardZone}'))::date)
                          AND""".replace("{standardZone}", STANDARD_ZONE)
                        + APPLYING
                        + " ORDER BY p.position DESC, c.starts_on DESC, c.id LIMIT 1")
                .param("now", OffsetDateTime.now(clock))
                .param("service", service.value())
                .param("customer", customer.value())
                .query((rs, rowNum) -> new ContractId(rs.getObject("id", UUID.class)))
                .optional();
    }

    @Override
    public List<Contract> findApplyingTo(UserId customer) {
        return withOptions(jdbc.sql(SELECT + " WHERE" + APPLYING + " ORDER BY lower(s.name), c.starts_on DESC")
                .param("customer", customer.value())
                .query(JdbcContracts::contract)
                .list());
    }

    @Override
    public Optional<Contract> find(ContractId id) {
        return jdbc.sql(SELECT + " WHERE c.id = :id")
                .param("id", id.value())
                .query(JdbcContracts::contract)
                .optional()
                .map(contract -> withOptions(List.of(contract)).getFirst());
    }

    @Override
    public ContractId insert(
            ItServiceId service, CustomerScope.Kind party, UUID partyId, ContractPeriod period, ContractTerms terms) {
        UUID id = jdbc.sql("""
                        INSERT INTO contracts (service_id, company_id, organization_id, starts_on, ends_on, plan_id)
                        VALUES (:service, :company, :organization, :startsOn, :endsOn, :plan)
                        RETURNING id
                        """)
                .param("service", service.value())
                .param("company", party == CustomerScope.Kind.COMPANY ? partyId : null)
                .param("organization", party == CustomerScope.Kind.ORGANIZATION ? partyId : null)
                .param("startsOn", period.startsOn())
                .param("endsOn", period.endsOn())
                .param("plan", terms.plan().value())
                .query(UUID.class)
                .single();
        addOptions(new ContractId(id), terms);
        return new ContractId(id);
    }

    @Override
    public void changeTerms(ContractId id, ContractTerms terms) {
        jdbc.sql("UPDATE contracts SET plan_id = :plan WHERE id = :id")
                .param("id", id.value())
                .param("plan", terms.plan().value())
                .update();
        jdbc.sql("DELETE FROM contract_options WHERE contract_id = :id")
                .param("id", id.value())
                .update();
        addOptions(id, terms);
    }

    private void addOptions(ContractId contract, ContractTerms terms) {
        terms.options()
                .forEach(option -> jdbc.sql(
                                "INSERT INTO contract_options (contract_id, option_id) VALUES (:contract, :option)")
                        .param("contract", contract.value())
                        .param("option", option.value())
                        .update());
    }

    private record OptionRow(UUID contract, ContractOption option) {}

    private List<Contract> withOptions(List<Contract> contracts) {
        Map<UUID, List<ContractOption>> options = jdbc
                .sql("""
                        SELECT c.id AS contract_id, o.id, o.name, o.description,
                               EXISTS (
                                   SELECT 1 FROM contract_options co WHERE co.contract_id = c.id AND co.option_id = o.id
                               ) AS added
                        FROM contracts c
                        JOIN service_options o ON o.service_id = c.service_id
                        WHERE c.id = ANY(:ids)
                          AND (EXISTS (
                                   SELECT 1 FROM contract_options co WHERE co.contract_id = c.id AND co.option_id = o.id
                               ) OR EXISTS (
                                   SELECT 1 FROM service_plan_options po WHERE po.plan_id = c.plan_id AND po.option_id = o.id
                               ))
                        ORDER BY lower(o.name)
                        """)
                .param(
                        "ids",
                        contracts.stream()
                                .map(contract -> contract.id().value())
                                .toArray(UUID[]::new))
                .query((rs, row) -> new OptionRow(
                        rs.getObject("contract_id", UUID.class),
                        new ContractOption(
                                new ServiceOptionId(rs.getObject("id", UUID.class)),
                                rs.getString("name"),
                                rs.getString("description"),
                                rs.getBoolean("added"))))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        OptionRow::contract, Collectors.mapping(OptionRow::option, Collectors.toList())));
        return contracts.stream()
                .map(contract ->
                        contract.withOptions(options.getOrDefault(contract.id().value(), List.of())))
                .toList();
    }

    @Override
    public void changePeriod(ContractId id, ContractPeriod period) {
        jdbc.sql("UPDATE contracts SET starts_on = :startsOn, ends_on = :endsOn WHERE id = :id")
                .param("id", id.value())
                .param("startsOn", period.startsOn())
                .param("endsOn", period.endsOn())
                .update();
    }

    @Override
    public void delete(ContractId id) {
        try {
            jdbc.sql("DELETE FROM contracts WHERE id = :id")
                    .param("id", id.value())
                    .update();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("contract " + id.value() + " is used by requests; end it instead");
        }
    }

    private static Contract contract(ResultSet rs, int rowNum) throws SQLException {
        Date endsOn = rs.getDate("ends_on");
        return new Contract(
                new ContractId(rs.getObject("id", UUID.class)),
                new ItServiceId(rs.getObject("service_id", UUID.class)),
                rs.getString("service_name"),
                new CustomerScope(
                        CustomerScope.Kind.valueOf(rs.getString("party_kind")),
                        rs.getObject("party_id", UUID.class),
                        rs.getString("party_name")),
                new ContractPeriod(
                        rs.getObject("starts_on", LocalDate.class), endsOn == null ? null : endsOn.toLocalDate()),
                new ContractPlan(
                        new ServicePlanId(rs.getObject("plan_id", UUID.class)),
                        rs.getString("plan_name"),
                        rs.getString("plan_description"),
                        availabilityTargetOf(rs.getBigDecimal("plan_availability_target"))),
                List.of());
    }

    private static @Nullable AvailabilityTarget availabilityTargetOf(@Nullable BigDecimal percent) {
        return percent == null ? null : new AvailabilityTarget(percent);
    }
}
