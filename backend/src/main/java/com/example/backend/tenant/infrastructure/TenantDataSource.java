package com.example.backend.tenant.infrastructure;

import com.example.backend.tenant.domain.TenantId;
import com.zaxxer.hikari.HikariDataSource;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.jdbc.datasource.DelegatingDataSource;

class TenantDataSource extends DelegatingDataSource implements AutoCloseable {

    private static final String SET_TENANT = "SELECT set_config('app.tenant_id', ?, false)";

    private final HikariDataSource pool;
    private final Supplier<Optional<TenantId>> currentTenant;

    TenantDataSource(HikariDataSource pool, Supplier<Optional<TenantId>> currentTenant) {
        super(pool);
        this.pool = pool;
        this.currentTenant = currentTenant;
    }

    @Override
    public Connection getConnection() throws SQLException {
        return forTenant(pool.getConnection());
    }

    @Override
    public void close() {
        pool.close();
    }

    private Connection forTenant(Connection connection) throws SQLException {
        try {
            setTenant(
                    connection,
                    currentTenant.get().map(tenant -> tenant.value().toString()).orElse(""));
        } catch (SQLException | RuntimeException e) {
            connection.close();
            throw e;
        }
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(), new Class<?>[] {Connection.class}, (proxy, method, arguments) -> {
                    if (method.getName().equals("close")) {
                        release(connection);
                        return null;
                    }
                    try {
                        return method.invoke(connection, arguments);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }

    private static void release(Connection connection) throws SQLException {
        try (connection) {
            if (!connection.isClosed()) {
                if (!connection.getAutoCommit()) {
                    connection.rollback();
                    connection.setAutoCommit(true);
                }
                setTenant(connection, "");
            }
        }
    }

    private static void setTenant(Connection connection, String tenant) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SET_TENANT)) {
            statement.setString(1, tenant);
            statement.execute();
        }
    }
}
