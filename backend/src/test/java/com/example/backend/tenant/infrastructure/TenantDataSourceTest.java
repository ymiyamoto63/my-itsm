package com.example.backend.tenant.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.ApiTest;
import com.example.backend.tenant.application.CurrentServiceAccounts.Visibility;
import com.example.backend.tenant.domain.ServiceAccountId;
import com.example.backend.tenant.domain.TenantId;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;

class TenantDataSourceTest extends ApiTest {

    private static final TenantId TENANT = new TenantId(UUID.fromString("00000000-0000-0000-0000-000000000002"));

    private static final ServiceAccountId FIRST = new ServiceAccountId(UUID.randomUUID());
    private static final ServiceAccountId SECOND = new ServiceAccountId(UUID.randomUUID());
    private static final Visibility VISIBILITY = Visibility.of(Set.of(SECOND, FIRST), Optional.of(FIRST));

    @Autowired
    private Environment environment;

    private HikariDataSource pool = new HikariDataSource();

    @BeforeEach
    void setUpPool() {
        pool.setJdbcUrl(environment.getRequiredProperty("spring.datasource.url"));
        pool.setUsername(environment.getRequiredProperty("spring.datasource.username"));
        pool.setPassword(environment.getRequiredProperty("spring.datasource.password"));
        pool.setMaximumPoolSize(1);
        pool.setConnectionTimeout(1000);
    }

    @AfterEach
    void closePool() {
        pool.close();
    }

    @Test
    void aBorrowedConnectionWorksForTheCurrentTenant() throws SQLException {
        try (Connection connection =
                new TenantDataSource(pool, () -> Optional.of(TENANT), () -> Optional.of(VISIBILITY)).getConnection()) {
            assertThat(tenantOf(connection)).isEqualTo(TENANT.value().toString());
        }
    }

    @Test
    void aBorrowedConnectionSeesTheCurrentServiceAccounts() throws SQLException {
        try (Connection connection =
                new TenantDataSource(pool, () -> Optional.of(TENANT), () -> Optional.of(VISIBILITY)).getConnection()) {
            assertThat(serviceAccountsOf(connection)).isEqualTo(VISIBILITY.setting());
        }
    }

    @Test
    void aConnectionBorrowedWithoutServiceAccountsSeesNone() throws SQLException {
        try (Connection connection =
                new TenantDataSource(pool, () -> Optional.of(TENANT), Optional::empty).getConnection()) {
            assertThat(serviceAccountsOf(connection)).isEmpty();
        }
    }

    @Test
    void aReturnedConnectionKeepsNoTenant() throws SQLException {
        new TenantDataSource(pool, () -> Optional.of(TENANT), () -> Optional.of(VISIBILITY))
                .getConnection()
                .close();

        assertThat(tenantOfPooledConnection()).isEmpty();
        try (Connection connection = pool.getConnection()) {
            assertThat(serviceAccountsOf(connection)).isEmpty();
        }
    }

    @Test
    void aConnectionReturnedInsideAFailedTransactionGoesBackToThePoolWithoutATenant() throws SQLException {
        Connection connection =
                new TenantDataSource(pool, () -> Optional.of(TENANT), () -> Optional.of(VISIBILITY)).getConnection();
        connection.setAutoCommit(false);
        try (Statement statement = connection.createStatement()) {
            assertThatThrownBy(() -> statement.execute("SELECT 1 / 0")).isInstanceOf(SQLException.class);
        }
        connection.close();

        assertThat(tenantOfPooledConnection()).isEmpty();
    }

    @Test
    void aConnectionReturnedInsideAnOpenTransactionGoesBackWithoutATenant() throws SQLException {
        Connection connection =
                new TenantDataSource(pool, () -> Optional.of(TENANT), () -> Optional.of(VISIBILITY)).getConnection();
        connection.setAutoCommit(false);
        tenantOf(connection);
        connection.close();

        assertThat(tenantOfPooledConnection()).isEmpty();
    }

    @Test
    void closingTheDataSourceClosesItsPool() {
        new TenantDataSource(pool, () -> Optional.of(TENANT), () -> Optional.of(VISIBILITY)).close();

        assertThat(pool.isClosed()).isTrue();
    }

    @Test
    void workLeftInAnOpenTransactionIsDiscardedWhenTheConnectionIsReturned() throws SQLException {
        Connection connection =
                new TenantDataSource(pool, () -> Optional.of(TENANT), () -> Optional.of(VISIBILITY)).getConnection();
        connection.setAutoCommit(false);
        try (Statement statement = connection.createStatement()) {
            statement.execute("SELECT set_config('app.unfinished', 'left', false)");
        }
        connection.close();

        try (Connection pooled = pool.getConnection();
                Statement statement = pooled.createStatement();
                var result = statement.executeQuery("SELECT coalesce(current_setting('app.unfinished', true), '')")) {
            result.next();
            assertThat(result.getString(1)).isEmpty();
        }
    }

    @Test
    void aConnectionBorrowedWithoutATenantCanReadNoTenantsRows() throws SQLException {
        try (Connection connection = new TenantDataSource(pool, Optional::empty, Optional::empty).getConnection()) {
            assertThat(tenantOf(connection)).isEmpty();
        }
    }

    @Test
    void aConnectionIsGivenBackWhenTheTenantIsUnknown() throws SQLException {
        var unknown = new TenantDataSource(
                pool,
                () -> {
                    throw new IllegalStateException("no tenant");
                },
                () -> Optional.of(VISIBILITY));

        assertThatThrownBy(unknown::getConnection).hasMessage("no tenant");
        assertThat(tenantOfPooledConnection()).isEmpty();
    }

    @Test
    void closingTwiceIsHarmless() throws SQLException {
        Connection connection =
                new TenantDataSource(pool, () -> Optional.of(TENANT), () -> Optional.of(VISIBILITY)).getConnection();
        connection.close();
        connection.close();

        assertThat(connection.isClosed()).isTrue();
        assertThat(tenantOfPooledConnection()).isEmpty();
    }

    private String tenantOfPooledConnection() throws SQLException {
        try (Connection connection = pool.getConnection()) {
            return tenantOf(connection);
        }
    }

    private static String tenantOf(Connection connection) throws SQLException {
        return setting(connection, "app.tenant_id");
    }

    private static String serviceAccountsOf(Connection connection) throws SQLException {
        return setting(connection, "app.service_accounts");
    }

    private static String setting(Connection connection, String name) throws SQLException {
        try (Statement statement = connection.createStatement();
                var result = statement.executeQuery("SELECT coalesce(current_setting('" + name + "', true), '')")) {
            result.next();
            return result.getString(1);
        }
    }
}
