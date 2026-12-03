package com.example.backend.serviceaccount.infrastructure;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.serviceaccount.application.ServiceAccounts;
import com.example.backend.serviceaccount.domain.Place;
import com.example.backend.serviceaccount.domain.PlaceId;
import com.example.backend.serviceaccount.domain.PlaceKind;
import com.example.backend.serviceaccount.domain.ServiceAccount;
import com.example.backend.serviceaccount.domain.UnitName;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.tenant.domain.ServiceAccountId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcServiceAccounts implements ServiceAccounts {

    private static final String SELECT = """
            SELECT a.id, a.name, a.is_default,
                   a.site_id, site.name AS site_name,
                   a.department_id, department.name AS department_name
            FROM service_accounts a
            LEFT JOIN sites site ON site.id = a.site_id
            LEFT JOIN departments department ON department.id = a.department_id
            """;
    private static final String ORDER = " ORDER BY a.is_default DESC, lower(a.name), a.id";

    private final JdbcClient jdbc;

    JdbcServiceAccounts(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ServiceAccount> findAll() {
        return jdbc.sql(SELECT + ORDER).query(JdbcServiceAccounts::account).list();
    }

    @Override
    public Optional<ServiceAccount> findById(ServiceAccountId id) {
        return jdbc.sql(SELECT + "WHERE a.id = :id")
                .param("id", id.value())
                .query(JdbcServiceAccounts::account)
                .optional();
    }

    @Override
    public List<ServiceAccount> findByMember(UserId member) {
        return jdbc.sql(SELECT
                        + "JOIN service_account_members m ON m.service_account_id = a.id WHERE m.user_id = :member"
                        + ORDER)
                .param("member", member.value())
                .query(JdbcServiceAccounts::account)
                .list();
    }

    @Override
    public ServiceAccount defaultAccount() {
        return jdbc.sql(SELECT + "WHERE a.is_default")
                .query(JdbcServiceAccounts::account)
                .single();
    }

    @Override
    public ServiceAccount insert(UnitName name, Optional<PlaceId> site, Optional<PlaceId> department) {
        UUID id;
        try {
            id = jdbc.sql("""
                            INSERT INTO service_accounts (name, site_id, department_id)
                            VALUES (:name, :site, :department)
                            RETURNING id
                            """)
                    .param("name", name.value())
                    .param("site", site.map(PlaceId::value).orElse(null))
                    .param("department", department.map(PlaceId::value).orElse(null))
                    .query(UUID.class)
                    .single();
        } catch (DuplicateKeyException e) {
            throw taken(e);
        }
        return findById(new ServiceAccountId(id)).orElseThrow();
    }

    @Override
    public void update(ServiceAccountId id, UnitName name, Optional<PlaceId> site, Optional<PlaceId> department) {
        try {
            jdbc.sql("""
                            UPDATE service_accounts SET name = :name, site_id = :site, department_id = :department
                            WHERE id = :id
                            """)
                    .param("id", id.value())
                    .param("name", name.value())
                    .param("site", site.map(PlaceId::value).orElse(null))
                    .param("department", department.map(PlaceId::value).orElse(null))
                    .update();
        } catch (DuplicateKeyException e) {
            throw taken(e);
        }
    }

    @Override
    public void delete(ServiceAccountId id) {
        try {
            jdbc.sql("DELETE FROM service_accounts WHERE id = :id")
                    .param("id", id.value())
                    .update();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("the service account still holds data");
        }
    }

    @Override
    public List<User> findMembers(ServiceAccountId id) {
        return jdbc.sql("""
                        SELECT u.id, u.email, u.display_name, u.role
                        FROM users u
                        JOIN service_account_members m ON m.user_id = u.id
                        WHERE m.service_account_id = :account
                        ORDER BY u.display_name, u.email
                        """)
                .param("account", id.value())
                .query((rs, rowNum) -> new User(
                        new UserId(rs.getObject("id", UUID.class)),
                        new EmailAddress(rs.getString("email")),
                        rs.getString("display_name"),
                        Role.valueOf(rs.getString("role"))))
                .list();
    }

    @Override
    public void addMember(ServiceAccountId id, UserId member) {
        jdbc.sql("""
                        INSERT INTO service_account_members (service_account_id, user_id)
                        VALUES (:account, :member)
                        ON CONFLICT DO NOTHING
                        """)
                .param("account", id.value())
                .param("member", member.value())
                .update();
    }

    @Override
    public void removeMember(ServiceAccountId id, UserId member) {
        jdbc.sql("DELETE FROM service_account_members WHERE service_account_id = :account AND user_id = :member")
                .param("account", id.value())
                .param("member", member.value())
                .update();
    }

    @Override
    public List<Place> places(PlaceKind kind) {
        return jdbc.sql("SELECT id, name FROM " + table(kind) + " ORDER BY lower(name), id")
                .query(JdbcServiceAccounts::place)
                .list();
    }

    @Override
    public Place insertPlace(PlaceKind kind, UnitName name) {
        try {
            return jdbc.sql("INSERT INTO " + table(kind) + " (name) VALUES (:name) RETURNING id, name")
                    .param("name", name.value())
                    .query(JdbcServiceAccounts::place)
                    .single();
        } catch (DuplicateKeyException e) {
            throw nameTaken();
        }
    }

    @Override
    public void renamePlace(PlaceKind kind, PlaceId id, UnitName name) {
        try {
            jdbc.sql("UPDATE " + table(kind) + " SET name = :name WHERE id = :id")
                    .param("id", id.value())
                    .param("name", name.value())
                    .update();
        } catch (DuplicateKeyException e) {
            throw nameTaken();
        }
    }

    @Override
    public void deletePlace(PlaceKind kind, PlaceId id) {
        try {
            jdbc.sql("DELETE FROM " + table(kind) + " WHERE id = :id")
                    .param("id", id.value())
                    .update();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("a service account still uses it");
        }
    }

    private static String table(PlaceKind kind) {
        return switch (kind) {
            case SITE -> "sites";
            case DEPARTMENT -> "departments";
        };
    }

    private static ServiceAccount account(ResultSet rs, int rowNum) throws SQLException {
        return new ServiceAccount(
                new ServiceAccountId(rs.getObject("id", UUID.class)),
                rs.getString("name"),
                place(rs, "site_id", "site_name"),
                place(rs, "department_id", "department_name"),
                rs.getBoolean("is_default"));
    }

    private static @Nullable Place place(ResultSet rs, String id, String name) throws SQLException {
        UUID value = rs.getObject(id, UUID.class);
        return value == null ? null : new Place(new PlaceId(value), rs.getString(name));
    }

    private static Place place(ResultSet rs, int rowNum) throws SQLException {
        return new Place(new PlaceId(rs.getObject("id", UUID.class)), rs.getString("name"));
    }

    private static ConflictException taken(DuplicateKeyException e) {
        return String.valueOf(e.getMessage()).contains("service_accounts_place_key")
                ? new ConflictException("the site and department already have a service account")
                : nameTaken();
    }

    private static ConflictException nameTaken() {
        return new ConflictException("the name is already used");
    }
}
