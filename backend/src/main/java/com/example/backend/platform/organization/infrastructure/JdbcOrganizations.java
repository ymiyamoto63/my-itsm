package com.example.backend.platform.organization.infrastructure;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.organization.domain.OrganizationName;
import com.example.backend.shared.domain.ConflictException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcOrganizations implements Organizations {

    private final JdbcClient jdbc;

    JdbcOrganizations(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Organization> findAll() {
        return jdbc.sql("SELECT id, name FROM organizations ORDER BY lower(name)")
                .query(JdbcOrganizations::organization)
                .list();
    }

    @Override
    public Optional<Organization> findById(OrganizationId id) {
        return jdbc.sql("SELECT id, name FROM organizations WHERE id = :id")
                .param("id", id.value())
                .query(JdbcOrganizations::organization)
                .optional();
    }

    @Override
    public List<Organization> findByMember(UserId member) {
        return jdbc.sql("""
                        SELECT o.id, o.name
                        FROM organizations o
                        JOIN organization_members m ON m.organization_id = o.id
                        WHERE m.user_id = :member
                        ORDER BY lower(o.name)
                        """)
                .param("member", member.value())
                .query(JdbcOrganizations::organization)
                .list();
    }

    @Override
    public Memberships membershipsOf(UserId member) {
        Set<OrganizationId> organizations = new HashSet<>();
        Set<CustomerCompanyId> companies = new HashSet<>();
        jdbc.sql("""
                        SELECT o.id, o.company_id
                        FROM organizations o
                        JOIN organization_members m ON m.organization_id = o.id
                        WHERE m.user_id = :member
                        """).param("member", member.value()).query(rs -> {
            organizations.add(new OrganizationId(rs.getObject("id", UUID.class)));
            companies.add(new CustomerCompanyId(rs.getObject("company_id", UUID.class)));
        });
        return new Memberships(organizations, companies);
    }

    @Override
    public Memberships spanOf(CustomerScopeId scope) {
        Set<OrganizationId> organizations = new HashSet<>();
        Set<CustomerCompanyId> companies = new HashSet<>();
        if (scope.kind() == CustomerScope.Kind.COMPANY) {
            companies.add(new CustomerCompanyId(scope.id()));
        }
        jdbc.sql(
                        scope.kind() == CustomerScope.Kind.COMPANY
                                ? "SELECT id, company_id FROM organizations WHERE company_id = :id"
                                : "SELECT id, company_id FROM organizations WHERE id = :id")
                .param("id", scope.id())
                .query(rs -> {
                    organizations.add(new OrganizationId(rs.getObject("id", UUID.class)));
                    companies.add(new CustomerCompanyId(rs.getObject("company_id", UUID.class)));
                });
        return new Memberships(organizations, companies);
    }

    @Override
    public Organization insert(OrganizationName name, CustomerCompanyId company) {
        try {
            return jdbc.sql("""
                            INSERT INTO organizations (name, company_id)
                            VALUES (:name, :company)
                            RETURNING id, name
                            """)
                    .param("name", name.value())
                    .param("company", company.value())
                    .query(JdbcOrganizations::organization)
                    .single();
        } catch (DuplicateKeyException e) {
            throw nameTaken(name);
        }
    }

    @Override
    public void rename(OrganizationId id, OrganizationName name) {
        try {
            jdbc.sql("UPDATE organizations SET name = :name WHERE id = :id")
                    .param("id", id.value())
                    .param("name", name.value())
                    .update();
        } catch (DuplicateKeyException e) {
            throw nameTaken(name);
        }
    }

    @Override
    public void moveTo(OrganizationId id, CustomerCompanyId company) {
        jdbc.sql("UPDATE organizations SET company_id = :company WHERE id = :id")
                .param("id", id.value())
                .param("company", company.value())
                .update();
    }

    @Override
    public void delete(OrganizationId id) {
        try {
            jdbc.sql("DELETE FROM organizations WHERE id = :id")
                    .param("id", id.value())
                    .update();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException(
                    "organization " + id.value() + " still has assets or contracts used by requests");
        }
    }

    @Override
    public List<User> findMembers(OrganizationId id) {
        return jdbc.sql("""
                        SELECT u.id, u.email, u.display_name, u.role
                        FROM users u
                        JOIN organization_members m ON m.user_id = u.id
                        WHERE m.organization_id = :organization
                        ORDER BY u.display_name, u.email
                        """)
                .param("organization", id.value())
                .query((rs, rowNum) -> new User(
                        new UserId(rs.getObject("id", UUID.class)),
                        new EmailAddress(rs.getString("email")),
                        rs.getString("display_name"),
                        Role.valueOf(rs.getString("role"))))
                .list();
    }

    @Override
    public void addMember(OrganizationId id, UserId member) {
        jdbc.sql("""
                        INSERT INTO organization_members (organization_id, user_id)
                        VALUES (:organization, :member)
                        ON CONFLICT DO NOTHING
                        """)
                .param("organization", id.value())
                .param("member", member.value())
                .update();
    }

    @Override
    public void removeMember(OrganizationId id, UserId member) {
        jdbc.sql("DELETE FROM organization_members WHERE organization_id = :organization AND user_id = :member")
                .param("organization", id.value())
                .param("member", member.value())
                .update();
    }

    private static Organization organization(ResultSet rs, int rowNum) throws SQLException {
        return new Organization(new OrganizationId(rs.getObject("id", UUID.class)), rs.getString("name"));
    }

    private static ConflictException nameTaken(OrganizationName name) {
        return new ConflictException("organization name " + name.value() + " is already used");
    }
}
