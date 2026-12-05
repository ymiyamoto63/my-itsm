package com.example.backend.configuration.servicecatalog.infrastructure;

import com.example.backend.configuration.servicecatalog.application.ItServices;
import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceTier;
import com.example.backend.platform.department.domain.DepartmentRole;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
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
class JdbcItServices implements ItServices {

    private static final String SELECT = "SELECT s.id, s.key, s.name, s.description, s.tier FROM support_desks s";

    private final JdbcClient jdbc;

    JdbcItServices(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ItService> findAll() {
        return withOwners(jdbc.sql(SELECT + " ORDER BY s.tier, lower(s.name)")
                .query(JdbcItServices::map)
                .list());
    }

    @Override
    public Optional<ItService> find(ItServiceId id) {
        return withOwners(jdbc.sql(SELECT + " WHERE s.id = :id")
                        .param("id", id.value())
                        .query(JdbcItServices::map)
                        .list())
                .stream()
                .findFirst();
    }

    @Override
    public Optional<ItService> findByKey(SupportDeskKey key) {
        return withOwners(jdbc.sql(SELECT + " WHERE s.key = :key")
                        .param("key", key.value())
                        .query(JdbcItServices::map)
                        .list())
                .stream()
                .findFirst();
    }

    @Override
    public List<ItService> findByIds(Set<ItServiceId> ids) {
        return withOwners(jdbc.sql(SELECT + " WHERE s.id = ANY(:ids) ORDER BY s.tier, lower(s.name)")
                .param("ids", ids.stream().map(ItServiceId::value).toArray(UUID[]::new))
                .query(JdbcItServices::map)
                .list());
    }

    @Override
    public void changeTier(ItServiceId id, ServiceTier tier) {
        jdbc.sql("UPDATE support_desks SET tier = :tier WHERE id = :id")
                .param("tier", tier.name())
                .param("id", id.value())
                .update();
    }

    private List<ItService> withOwners(List<ItService> services) {
        if (services.isEmpty()) {
            return services;
        }
        Map<UUID, List<Participant>> owners = jdbc
                .sql("""
                        SELECT s.id AS service_id, u.id, u.display_name
                        FROM support_desks s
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
                .map(service -> new ItService(
                        service.id(),
                        service.key(),
                        service.name(),
                        service.description(),
                        service.tier(),
                        owners.getOrDefault(service.id().value(), List.of())))
                .toList();
    }

    private static ItService map(ResultSet rs, int row) throws SQLException {
        return new ItService(
                new ItServiceId(rs.getObject("id", UUID.class)),
                new SupportDeskKey(rs.getString("key")),
                rs.getString("name"),
                rs.getString("description"),
                ServiceTier.valueOf(rs.getString("tier")),
                List.of());
    }
}
