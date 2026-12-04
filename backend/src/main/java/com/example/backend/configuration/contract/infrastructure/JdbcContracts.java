package com.example.backend.configuration.contract.infrastructure;

import com.example.backend.configuration.contract.application.Contracts;
import com.example.backend.configuration.contract.domain.Contract;
import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.configuration.contract.domain.ContractParty;
import com.example.backend.configuration.contract.domain.ContractPeriod;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcContracts implements Contracts {

    private static final String SELECT = """
            SELECT c.id, c.service_id, s.name AS service_name, c.starts_on, c.ends_on,
                   CASE WHEN c.company_id IS NULL THEN 'ORGANIZATION' ELSE 'COMPANY' END AS party_kind,
                   coalesce(c.company_id, c.organization_id) AS party_id,
                   coalesce(company.name, organization.name) AS party_name
            FROM contracts c
            JOIN services s ON s.id = c.service_id
            LEFT JOIN customer_companies company ON company.id = c.company_id
            LEFT JOIN organizations organization ON organization.id = c.organization_id
            """;

    private static final String ORDER = " ORDER BY party_kind, lower(coalesce(company.name, organization.name)),"
            + " lower(s.name), c.starts_on DESC";

    private final JdbcClient jdbc;

    JdbcContracts(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Contract> findByCompany(CustomerCompanyId company) {
        return jdbc.sql(SELECT + " WHERE c.company_id = :company OR organization.company_id = :company" + ORDER)
                .param("company", company.value())
                .query(JdbcContracts::contract)
                .list();
    }

    @Override
    public List<Contract> findByService(ItServiceId service) {
        return jdbc.sql(SELECT + " WHERE c.service_id = :service" + ORDER)
                .param("service", service.value())
                .query(JdbcContracts::contract)
                .list();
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
        return jdbc.sql(SELECT + " WHERE c.service_id = :service AND" + APPLYING + ORDER)
                .param("service", service.value())
                .param("customer", customer.value())
                .query(JdbcContracts::contract)
                .list();
    }

    @Override
    public List<Contract> findApplyingTo(UserId customer) {
        return jdbc.sql(SELECT + " WHERE" + APPLYING + " ORDER BY lower(s.name), c.starts_on DESC")
                .param("customer", customer.value())
                .query(JdbcContracts::contract)
                .list();
    }

    @Override
    public Optional<Contract> find(ContractId id) {
        return jdbc.sql(SELECT + " WHERE c.id = :id")
                .param("id", id.value())
                .query(JdbcContracts::contract)
                .optional();
    }

    @Override
    public ContractId insert(ItServiceId service, ContractParty.Kind party, UUID partyId, ContractPeriod period) {
        UUID id = jdbc.sql("""
                        INSERT INTO contracts (service_id, company_id, organization_id, starts_on, ends_on)
                        VALUES (:service, :company, :organization, :startsOn, :endsOn)
                        RETURNING id
                        """)
                .param("service", service.value())
                .param("company", party == ContractParty.Kind.COMPANY ? partyId : null)
                .param("organization", party == ContractParty.Kind.ORGANIZATION ? partyId : null)
                .param("startsOn", period.startsOn())
                .param("endsOn", period.endsOn())
                .query(UUID.class)
                .single();
        return new ContractId(id);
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
        jdbc.sql("DELETE FROM contracts WHERE id = :id").param("id", id.value()).update();
    }

    private static Contract contract(ResultSet rs, int rowNum) throws SQLException {
        Date endsOn = rs.getDate("ends_on");
        return new Contract(
                new ContractId(rs.getObject("id", UUID.class)),
                new ItServiceId(rs.getObject("service_id", UUID.class)),
                rs.getString("service_name"),
                new ContractParty(
                        ContractParty.Kind.valueOf(rs.getString("party_kind")),
                        rs.getObject("party_id", UUID.class),
                        rs.getString("party_name")),
                new ContractPeriod(
                        rs.getObject("starts_on", LocalDate.class), endsOn == null ? null : endsOn.toLocalDate()));
    }
}
