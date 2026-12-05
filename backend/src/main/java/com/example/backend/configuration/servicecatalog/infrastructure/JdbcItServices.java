package com.example.backend.configuration.servicecatalog.infrastructure;

import com.example.backend.configuration.servicecatalog.application.ItServices;
import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.configuration.servicecatalog.domain.ItServiceDraft;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceTier;
import com.example.backend.configuration.servicecatalog.domain.SupportDesk;
import com.example.backend.platform.department.domain.DepartmentRole;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.shared.domain.ConflictException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcItServices implements ItServices {

    private static final String SELECT = """
            SELECT s.id, s.name, s.description, s.tier, p.key AS support_desk_key, p.name AS support_desk_name
            FROM services s
            LEFT JOIN support_desks p ON p.id = s.support_desk_id
            """;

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
    public List<ItService> findByIds(Set<ItServiceId> ids) {
        return withOwners(jdbc.sql(SELECT + " WHERE s.id = ANY(:ids) ORDER BY s.tier, lower(s.name)")
                .param("ids", ids.stream().map(ItServiceId::value).toArray(UUID[]::new))
                .query(JdbcItServices::map)
                .list());
    }

    @Override
    public int count() {
        return jdbc.sql("SELECT count(*) FROM services").query(Integer.class).single();
    }

    @Override
    public ItServiceId insert(ItServiceDraft draft) {
        try {
            UUID id = written(jdbc.sql("""
                                    INSERT INTO services (name, description, tier, support_desk_id)
                                    VALUES (:name, :description, :tier, (SELECT id FROM support_desks WHERE key = :supportDesk))
                                    RETURNING id
                                    """), draft).query(UUID.class).single();
            return new ItServiceId(id);
        } catch (DuplicateKeyException e) {
            throw nameTaken(draft);
        }
    }

    @Override
    public void update(ItServiceId id, ItServiceDraft draft) {
        try {
            written(jdbc.sql("""
                                    UPDATE services
                                    SET name = :name, description = :description, tier = :tier,
                                        support_desk_id = (SELECT id FROM support_desks WHERE key = :supportDesk)
                                    WHERE id = :id
                                    """), draft).param("id", id.value()).update();
        } catch (DuplicateKeyException e) {
            throw nameTaken(draft);
        }
    }

    @Override
    public void delete(ItServiceId id) {
        jdbc.sql("DELETE FROM services WHERE id = :id").param("id", id.value()).update();
    }

    private static JdbcClient.StatementSpec written(JdbcClient.StatementSpec statement, ItServiceDraft draft) {
        SupportDeskKey supportDesk = draft.supportDesk();
        return statement
                .param("supportDesk", supportDesk == null ? null : supportDesk.value())
                .param("name", draft.name())
                .param("description", draft.description())
                .param("tier", draft.tier().name());
    }

    private static ConflictException nameTaken(ItServiceDraft draft) {
        return new ConflictException("a service is already named " + draft.name());
    }

    private List<ItService> withOwners(List<ItService> services) {
        if (services.isEmpty()) {
            return services;
        }
        Map<UUID, List<Participant>> owners = jdbc
                .sql("""
                        SELECT s.id AS service_id, u.id, u.display_name
                        FROM services s
                        JOIN support_desks p ON p.id = s.support_desk_id
                        JOIN department_members m ON m.department_id = p.department_id AND m.role = :lead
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
                        service.draft(),
                        owners.getOrDefault(service.id().value(), List.of()),
                        service.supportDesk()))
                .toList();
    }

    private static ItService map(ResultSet rs, int row) throws SQLException {
        String supportDesk = rs.getString("support_desk_key");
        return new ItService(
                new ItServiceId(rs.getObject("id", UUID.class)),
                new ItServiceDraft(
                        rs.getString("name"),
                        rs.getString("description"),
                        ServiceTier.valueOf(rs.getString("tier")),
                        supportDesk == null ? null : new SupportDeskKey(supportDesk)),
                List.of(),
                supportDesk == null
                        ? null
                        : new SupportDesk(new SupportDeskKey(supportDesk), rs.getString("support_desk_name")));
    }
}
