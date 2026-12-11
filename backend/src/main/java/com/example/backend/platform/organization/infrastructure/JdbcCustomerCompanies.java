package com.example.backend.platform.organization.infrastructure;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.application.CustomerCompanies;
import com.example.backend.platform.organization.domain.CustomerCompany;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerCompanyName;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.shared.domain.ConflictException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcCustomerCompanies implements CustomerCompanies {

    private static final String SELECT_WITH_ORGANIZATIONS = """
            SELECT c.id, c.name, o.id AS organization_id, o.name AS organization_name
            FROM customer_companies c
            LEFT JOIN organizations o ON o.company_id = c.id
            """;

    private record Row(UUID id, String name, Optional<Organization> organization) {}

    private record Company(String name, List<Organization> organizations) {}

    private final JdbcClient jdbc;

    JdbcCustomerCompanies(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<CustomerCompany> findAll() {
        return companies(jdbc.sql(SELECT_WITH_ORGANIZATIONS + " ORDER BY lower(c.name), lower(o.name)")
                .query(JdbcCustomerCompanies::row)
                .list());
    }

    @Override
    public List<CustomerCompany> findByMember(UserId member) {
        return companies(jdbc.sql(SELECT_WITH_ORGANIZATIONS + """
                         WHERE c.id IN (
                            SELECT mo.company_id FROM organizations mo
                            JOIN organization_members m ON m.organization_id = mo.id
                            WHERE m.user_id = :member
                        )
                        ORDER BY lower(c.name), lower(o.name)""")
                .param("member", member.value())
                .query(JdbcCustomerCompanies::row)
                .list());
    }

    @Override
    public Optional<CustomerCompany> findById(CustomerCompanyId id) {
        return companies(jdbc.sql(SELECT_WITH_ORGANIZATIONS + " WHERE c.id = :id ORDER BY lower(o.name)")
                        .param("id", id.value())
                        .query(JdbcCustomerCompanies::row)
                        .list())
                .stream()
                .findFirst();
    }

    @Override
    public CustomerCompany findByOrganization(OrganizationId organization) {
        UUID company = jdbc.sql("SELECT company_id FROM organizations WHERE id = :organization")
                .param("organization", organization.value())
                .query(UUID.class)
                .single();
        return findById(new CustomerCompanyId(company)).orElseThrow();
    }

    @Override
    public CustomerCompany insert(CustomerCompanyName name) {
        try {
            UUID id = jdbc.sql("INSERT INTO customer_companies (name) VALUES (:name) RETURNING id")
                    .param("name", name.value())
                    .query(UUID.class)
                    .single();
            return new CustomerCompany(new CustomerCompanyId(id), name.value(), List.of());
        } catch (DuplicateKeyException e) {
            throw nameTaken(name);
        }
    }

    @Override
    public void rename(CustomerCompanyId id, CustomerCompanyName name) {
        try {
            jdbc.sql("UPDATE customer_companies SET name = :name WHERE id = :id")
                    .param("id", id.value())
                    .param("name", name.value())
                    .update();
        } catch (DuplicateKeyException e) {
            throw nameTaken(name);
        }
    }

    @Override
    public void delete(CustomerCompanyId id) {
        try {
            jdbc.sql("DELETE FROM customer_companies WHERE id = :id")
                    .param("id", id.value())
                    .update();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException(
                    "customer company " + id.value() + " still has assets or contracts used by requests");
        }
    }

    private static Row row(ResultSet rs, int rowNum) throws SQLException {
        UUID organizationId = rs.getObject("organization_id", UUID.class);
        return new Row(
                rs.getObject("id", UUID.class),
                rs.getString("name"),
                organizationId == null
                        ? Optional.empty()
                        : Optional.of(new Organization(
                                new OrganizationId(organizationId), rs.getString("organization_name"))));
    }

    private static List<CustomerCompany> companies(List<Row> rows) {
        Map<UUID, Company> companies = new LinkedHashMap<>();
        for (Row row : rows) {
            Company company = companies.computeIfAbsent(row.id(), id -> new Company(row.name(), new ArrayList<>()));
            row.organization().ifPresent(company.organizations()::add);
        }
        return companies.entrySet().stream()
                .map(entry -> new CustomerCompany(
                        new CustomerCompanyId(entry.getKey()),
                        entry.getValue().name(),
                        entry.getValue().organizations()))
                .toList();
    }

    private static ConflictException nameTaken(CustomerCompanyName name) {
        return new ConflictException("customer company name " + name.value() + " is already used");
    }
}
