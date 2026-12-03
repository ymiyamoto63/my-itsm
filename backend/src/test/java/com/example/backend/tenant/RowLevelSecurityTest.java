package com.example.backend.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.ApiTest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;

class RowLevelSecurityTest extends ApiTest {

    private static final AtomicInteger PROJECTS = new AtomicInteger();
    private static final String DEFAULT_TENANT = "00000000-0000-0000-0000-000000000001";

    @Autowired
    private Environment environment;

    private List<String> tablesWithRows = List.of();

    @BeforeEach
    void setUp() {
        var admin = signedIn("rls.admin@example.com", "管理者", "ADMIN");
        String projectKey = "RLS" + PROJECTS.incrementAndGet();
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "RLS", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        tablesWithRows = tenantTables().stream()
                .filter(table -> jdbc.sql("SELECT EXISTS (SELECT 1 FROM " + table + ")")
                        .query(Boolean.class)
                        .single())
                .toList();
    }

    @Test
    void theApplicationConnectsAsAUserThatCannotBypassTheRules() {
        var role = jdbc.sql("""
                        SELECT r.rolsuper, r.rolbypassrls, r.rolcreaterole,
                               (SELECT count(*) FROM pg_tables WHERE schemaname = 'public' AND tableowner = current_user)
                                   AS owned,
                               pg_has_role(current_user,
                                           (SELECT tableowner FROM pg_tables WHERE tablename = 'service_requests'),
                                           'MEMBER') AS owner_member,
                               has_table_privilege('tenants', 'INSERT') AS adds_tenants,
                               has_table_privilege('tenants', 'UPDATE') AS changes_tenants,
                               has_table_privilege('flyway_schema_history', 'SELECT') AS reads_migrations
                        FROM pg_roles r
                        WHERE r.rolname = current_user
                        """).query().singleRow();

        assertThat(role)
                .containsEntry("rolsuper", false)
                .containsEntry("rolbypassrls", false)
                .containsEntry("rolcreaterole", false)
                .containsEntry("owned", 0L)
                .containsEntry("owner_member", false)
                .containsEntry("adds_tenants", false)
                .containsEntry("changes_tenants", false)
                .containsEntry("reads_migrations", false);
    }

    @Test
    void sqlWithoutATenantFailsInsteadOfShowingRows() throws SQLException {
        assertThat(tablesWithRows).contains("users", "service_projects", "workflow_statuses");
        try (Connection connection = applicationConnection()) {
            for (String table : tablesWithRows) {
                assertThatThrownBy(() -> count(connection, table))
                        .as(table)
                        .isInstanceOf(SQLException.class)
                        .hasMessageContaining("app.tenant_id");
            }
        }
    }

    @Test
    void anotherTenantSeesNoRowOfThisOne() throws SQLException {
        UUID other = addTenant();
        try (Connection connection = applicationConnection()) {
            useTenant(connection, other.toString());
            List<String> leaking = new ArrayList<>();
            for (String table : tenantTables()) {
                if (countOfOtherTenants(connection, table) > 0) {
                    leaking.add(table);
                }
            }
            assertThat(leaking).as("tables showing rows of another tenant").isEmpty();
        } finally {
            removeTenant(other);
        }
    }

    @Test
    void rowsCannotBeWrittenIntoOrPointedAtAnotherTenant() throws SQLException {
        UUID other = addTenant();
        UUID user = UUID.fromString(idOf("rls.admin@example.com"));
        try (Connection connection = applicationConnection()) {
            connection.setAutoCommit(false);
            useTenant(connection, other.toString());
            UUID organization = insertOrganization(connection, "別テナントの組織");
            assertThat(count(connection, "organizations")).isEqualTo(1);

            assertThatThrownBy(() -> execute(
                            connection,
                            "INSERT INTO organizations (tenant_id, name) VALUES ('" + DEFAULT_TENANT + "', 'x')"))
                    .hasMessageContaining("row-level security");
            connection.rollback();

            useTenant(connection, other.toString());
            UUID again = insertOrganization(connection, "別テナントの組織");
            assertThatThrownBy(() -> execute(
                            connection,
                            "INSERT INTO organization_members (organization_id, user_id) VALUES ('" + again + "', '"
                                    + user + "')"))
                    .hasMessageContaining("foreign key");
            connection.rollback();

            useTenant(connection, DEFAULT_TENANT);
            assertThatThrownBy(() -> execute(
                            connection, "UPDATE users SET tenant_id = '" + other + "' WHERE id = '" + user + "'"))
                    .hasMessageContaining("row-level security");
            connection.rollback();
            assertThat(organization).isNotEqualTo(again);
        } finally {
            removeTenant(other);
        }
    }

    private List<String> tenantTables() {
        return jdbc.sql("""
                        SELECT c.relname
                        FROM pg_class c
                        JOIN pg_namespace n ON n.oid = c.relnamespace
                        WHERE n.nspname = 'public' AND c.relkind = 'r'
                          AND c.relname NOT IN ('tenants', 'operators', 'flyway_schema_history')
                        ORDER BY 1
                        """).query(String.class).list().stream()
                .map(Objects::requireNonNull)
                .toList();
    }

    private Connection applicationConnection() throws SQLException {
        return DriverManager.getConnection(
                environment.getRequiredProperty("spring.datasource.url"),
                environment.getRequiredProperty("spring.datasource.username"),
                environment.getRequiredProperty("spring.datasource.password"));
    }

    private Connection ownerConnection() throws SQLException {
        return DriverManager.getConnection(
                environment.getRequiredProperty("spring.datasource.url"),
                environment.getRequiredProperty("spring.flyway.user"),
                environment.getRequiredProperty("spring.flyway.password"));
    }

    private UUID addTenant() throws SQLException {
        try (Connection owner = ownerConnection();
                PreparedStatement statement =
                        owner.prepareStatement("INSERT INTO tenants (slug, name) VALUES (?, ?) RETURNING id")) {
            String slug = "t" + UUID.randomUUID().toString().substring(0, 8);
            statement.setString(1, slug);
            statement.setString(2, slug);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getObject(1, UUID.class);
            }
        }
    }

    private void removeTenant(UUID tenant) throws SQLException {
        try (Connection owner = ownerConnection();
                PreparedStatement accounts =
                        owner.prepareStatement("DELETE FROM service_accounts WHERE tenant_id = ?");
                PreparedStatement statement = owner.prepareStatement("DELETE FROM tenants WHERE id = ?")) {
            accounts.setObject(1, tenant);
            accounts.executeUpdate();
            statement.setObject(1, tenant);
            statement.executeUpdate();
        }
    }

    private static void useTenant(Connection connection, String tenant) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT set_config('app.tenant_id', ?, false), set_config('app.service_accounts', 'all', false)")) {
            statement.setString(1, tenant);
            statement.execute();
        }
    }

    private static long countOfOtherTenants(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("SELECT count(*) FROM " + table
                        + " WHERE tenant_id IS DISTINCT FROM current_setting('app.tenant_id')::uuid")) {
            result.next();
            return result.getLong(1);
        }
    }

    private static long count(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("SELECT count(*) FROM " + table)) {
            result.next();
            return result.getLong(1);
        }
    }

    private static UUID insertOrganization(Connection connection, String name) throws SQLException {
        try (PreparedStatement statement =
                connection.prepareStatement("INSERT INTO organizations (name, service_account_id)"
                        + " VALUES (?, (SELECT id FROM service_accounts WHERE is_default)) RETURNING id")) {
            statement.setString(1, name);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getObject(1, UUID.class);
            }
        }
    }

    private static void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
