package com.example.backend.configuration.servicecatalog.infrastructure;

import com.example.backend.configuration.servicecatalog.application.CatalogEntries;
import com.example.backend.configuration.servicecatalog.domain.CatalogEntry;
import com.example.backend.configuration.servicecatalog.domain.ServiceTier;
import com.example.backend.platform.department.domain.DepartmentRole;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcCatalogEntries implements CatalogEntries {

    private static final String SELECT = "SELECT s.id, s.key, s.name, s.description, s.tier FROM services s";

    private final JdbcClient jdbc;

    JdbcCatalogEntries(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<CatalogEntry> findAll() {
        return withOwners(jdbc.sql(SELECT + " ORDER BY s.tier, lower(s.name)")
                .query(JdbcCatalogEntries::map)
                .list());
    }

    @Override
    public Optional<CatalogEntry> find(ItServiceId id) {
        return withOwners(jdbc.sql(SELECT + " WHERE s.id = :id")
                        .param("id", id.value())
                        .query(JdbcCatalogEntries::map)
                        .list())
                .stream()
                .findFirst();
    }

    @Override
    public Optional<CatalogEntry> findByKey(ItServiceKey key) {
        return withOwners(jdbc.sql(SELECT + " WHERE s.key = :key")
                        .param("key", key.value())
                        .query(JdbcCatalogEntries::map)
                        .list())
                .stream()
                .findFirst();
    }

    @Override
    public List<CatalogEntry> findByIds(Set<ItServiceId> ids) {
        return withOwners(jdbc.sql(SELECT + " WHERE s.id = ANY(:ids) ORDER BY s.tier, lower(s.name)")
                .param("ids", ids.stream().map(ItServiceId::value).toArray(UUID[]::new))
                .query(JdbcCatalogEntries::map)
                .list());
    }

    @Override
    public void changeTier(ItServiceId id, ServiceTier tier) {
        jdbc.sql("UPDATE services SET tier = :tier WHERE id = :id")
                .param("tier", tier.name())
                .param("id", id.value())
                .update();
    }

    private List<CatalogEntry> withOwners(List<CatalogEntry> services) {
        if (services.isEmpty()) {
            return services;
        }
        Map<UUID, List<Participant>> owners = jdbc
                .sql("""
                        SELECT s.id AS service_id, u.id, u.display_name
                        FROM services s
                        JOIN department_members m ON m.department_id = s.department_id AND m.role = :lead
                        JOIN users u ON u.id = m.user_id
                        WHERE s.id = ANY(:ids)
                        ORDER BY u.display_name, u.id
                        """)
                .param("lead", DepartmentRole.LEAD.name())
                .param(
                        "ids",
                        services.stream().map(service -> service.id().value()).toArray(UUID[]::new))
                .query((rs, rowNum) -> Map.entry(
                        rs.getObject("service_id", UUID.class),
                        new Participant(new UserId(rs.getObject("id", UUID.class)), rs.getString("display_name"))))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        return services.stream()
                .map(service -> new CatalogEntry(
                        service.id(),
                        service.key(),
                        service.name(),
                        service.description(),
                        service.tier(),
                        owners.getOrDefault(service.id().value(), List.of())))
                .toList();
    }

    private static CatalogEntry map(ResultSet rs, int row) throws SQLException {
        return new CatalogEntry(
                new ItServiceId(rs.getObject("id", UUID.class)),
                new ItServiceKey(rs.getString("key")),
                rs.getString("name"),
                rs.getString("description"),
                ServiceTier.valueOf(rs.getString("tier")),
                List.of());
    }
}
