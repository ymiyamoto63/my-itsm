package com.example.backend.tenant.infrastructure;

import com.example.backend.tenant.application.Tenants;
import com.example.backend.tenant.domain.Tenant;
import com.example.backend.tenant.domain.TenantId;
import com.example.backend.tenant.domain.TenantSlug;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcTenants implements Tenants {

    private final JdbcClient jdbc;

    JdbcTenants(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Tenant> findBySlug(TenantSlug slug) {
        return jdbc.sql("SELECT id, slug FROM tenants WHERE slug = :slug")
                .param("slug", slug.value())
                .query(JdbcTenants::tenant)
                .optional();
    }

    @Override
    public Optional<Tenant> find(TenantId id) {
        return jdbc.sql("SELECT id, slug FROM tenants WHERE id = :id")
                .param("id", id.value())
                .query(JdbcTenants::tenant)
                .optional();
    }

    @Override
    public List<Tenant> all() {
        return jdbc.sql("SELECT id, slug FROM tenants ORDER BY slug")
                .query(JdbcTenants::tenant)
                .list();
    }

    private static Tenant tenant(ResultSet row, int number) throws SQLException {
        return new Tenant(new TenantId(row.getObject("id", UUID.class)), new TenantSlug(row.getString("slug")));
    }
}
