package com.example.backend.configuration.servicecatalog.infrastructure;

import com.example.backend.configuration.servicecatalog.application.ItServices;
import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.configuration.servicecatalog.domain.ItServiceDraft;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceTier;
import com.example.backend.configuration.servicecatalog.domain.SupportDesk;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.shared.domain.ConflictException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcItServices implements ItServices {

    private static final String SELECT = """
            SELECT s.id, s.name, s.description, s.tier, s.owner_id, u.display_name AS owner_name,
                   p.key AS support_desk_key, p.name AS support_desk_name
            FROM services s
            LEFT JOIN users u ON u.id = s.owner_id
            LEFT JOIN support_desks p ON p.id = s.support_desk_id
            """;

    private final JdbcClient jdbc;

    JdbcItServices(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ItService> findAll() {
        return jdbc.sql(SELECT + " ORDER BY s.tier, lower(s.name)")
                .query(JdbcItServices::map)
                .list();
    }

    @Override
    public Optional<ItService> find(ItServiceId id) {
        return jdbc.sql(SELECT + " WHERE s.id = :id")
                .param("id", id.value())
                .query(JdbcItServices::map)
                .optional();
    }

    @Override
    public List<ItService> findByIds(Set<ItServiceId> ids) {
        return jdbc.sql(SELECT + " WHERE s.id = ANY(:ids) ORDER BY s.tier, lower(s.name)")
                .param("ids", ids.stream().map(ItServiceId::value).toArray(UUID[]::new))
                .query(JdbcItServices::map)
                .list();
    }

    @Override
    public int count() {
        return jdbc.sql("SELECT count(*) FROM services").query(Integer.class).single();
    }

    @Override
    public ItServiceId insert(ItServiceDraft draft) {
        try {
            UUID id = written(jdbc.sql("""
                                    INSERT INTO services (name, description, tier, owner_id, support_desk_id)
                                    VALUES (:name, :description, :tier, :owner, (SELECT id FROM support_desks WHERE key = :supportDesk))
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
                                    SET name = :name, description = :description, tier = :tier, owner_id = :owner,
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
        UserId owner = draft.owner();
        SupportDeskKey supportDesk = draft.supportDesk();
        return statement
                .param("supportDesk", supportDesk == null ? null : supportDesk.value())
                .param("name", draft.name())
                .param("description", draft.description())
                .param("tier", draft.tier().name())
                .param("owner", owner == null ? null : owner.value());
    }

    private static ConflictException nameTaken(ItServiceDraft draft) {
        return new ConflictException("a service is already named " + draft.name());
    }

    private static ItService map(ResultSet rs, int row) throws SQLException {
        UUID owner = rs.getObject("owner_id", UUID.class);
        String supportDesk = rs.getString("support_desk_key");
        return new ItService(
                new ItServiceId(rs.getObject("id", UUID.class)),
                new ItServiceDraft(
                        rs.getString("name"),
                        rs.getString("description"),
                        ServiceTier.valueOf(rs.getString("tier")),
                        owner == null ? null : new UserId(owner),
                        supportDesk == null ? null : new SupportDeskKey(supportDesk)),
                owner == null ? null : new Participant(new UserId(owner), rs.getString("owner_name")),
                supportDesk == null
                        ? null
                        : new SupportDesk(new SupportDeskKey(supportDesk), rs.getString("support_desk_name")));
    }
}
