package com.example.backend.tenant.infrastructure;

import com.example.backend.tenant.application.Tenants;
import com.example.backend.tenant.domain.Tenant;
import com.example.backend.tenant.domain.TenantId;
import com.example.backend.tenant.domain.TenantName;
import com.example.backend.tenant.domain.TenantSlug;
import com.example.backend.tenant.domain.TenantStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcTenants implements Tenants {

    private static final String COLUMNS = "SELECT id, slug, name, status, created_at FROM tenants";

    private final JdbcClient jdbc;

    JdbcTenants(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Tenant> findActiveBySlug(TenantSlug slug) {
        return jdbc.sql(COLUMNS + " WHERE slug = :slug AND status = 'ACTIVE'")
                .param("slug", slug.value())
                .query(JdbcTenants::tenant)
                .optional();
    }

    @Override
    public Optional<Tenant> find(TenantId id) {
        return jdbc.sql(COLUMNS + " WHERE id = :id")
                .param("id", id.value())
                .query(JdbcTenants::tenant)
                .optional();
    }

    @Override
    public List<Tenant> active() {
        return jdbc.sql(COLUMNS + " WHERE status = 'ACTIVE' ORDER BY slug")
                .query(JdbcTenants::tenant)
                .list();
    }

    @Override
    public List<Tenant> all() {
        return jdbc.sql(COLUMNS + " ORDER BY slug").query(JdbcTenants::tenant).list();
    }

    @Override
    public Optional<Tenant> create(TenantSlug slug, TenantName name) {
        return jdbc.sql("SELECT create_tenant(:slug, :name)")
                .param("slug", slug.value())
                .param("name", name.value())
                .query((row, number) -> Optional.ofNullable(row.getObject(1, UUID.class)))
                .single()
                .flatMap(id -> find(new TenantId(id)));
    }

    @Override
    public void renameCurrent(TenantName name) {
        jdbc.sql("SELECT rename_current_tenant(:name)")
                .param("name", name.value())
                .query()
                .singleRow();
    }

    @Override
    public boolean setStatus(TenantId id, TenantStatus status) {
        return jdbc.sql("SELECT set_tenant_status(:id, :status)")
                .param("id", id.value())
                .param("status", status.name())
                .query(Boolean.class)
                .single();
    }

    @Override
    public boolean deleteSuspended(TenantId id) {
        return jdbc.sql("SELECT delete_tenant(:id)")
                .param("id", id.value())
                .query(Boolean.class)
                .single();
    }

    private static Tenant tenant(ResultSet row, int number) throws SQLException {
        return new Tenant(
                new TenantId(row.getObject("id", UUID.class)),
                new TenantSlug(row.getString("slug")),
                new TenantName(row.getString("name")),
                TenantStatus.valueOf(row.getString("status")),
                row.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
