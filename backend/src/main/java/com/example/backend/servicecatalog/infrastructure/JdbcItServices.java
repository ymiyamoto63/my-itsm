package com.example.backend.servicecatalog.infrastructure;

import com.example.backend.servicecatalog.application.ItServices;
import com.example.backend.servicecatalog.domain.ItService;
import com.example.backend.servicecatalog.domain.ItServiceDraft;
import com.example.backend.servicecatalog.domain.ItServiceId;
import com.example.backend.servicecatalog.domain.ServiceTier;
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

    private static final String SELECT = "SELECT id, name, description, tier FROM services";

    private final JdbcClient jdbc;

    JdbcItServices(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ItService> findAll() {
        return jdbc.sql(SELECT + " ORDER BY tier, lower(name)")
                .query(JdbcItServices::map)
                .list();
    }

    @Override
    public Optional<ItService> find(ItServiceId id) {
        return jdbc.sql(SELECT + " WHERE id = :id")
                .param("id", id.value())
                .query(JdbcItServices::map)
                .optional();
    }

    @Override
    public List<ItService> findByIds(Set<ItServiceId> ids) {
        return jdbc.sql(SELECT + " WHERE id = ANY(:ids) ORDER BY tier, lower(name)")
                .param("ids", ids.stream().map(ItServiceId::value).toArray(UUID[]::new))
                .query(JdbcItServices::map)
                .list();
    }

    @Override
    public int count() {
        return jdbc.sql("SELECT count(*) FROM services").query(Integer.class).single();
    }

    @Override
    public ItService insert(ItServiceDraft draft) {
        try {
            UUID id = written(jdbc.sql("""
                                    INSERT INTO services (name, description, tier)
                                    VALUES (:name, :description, :tier)
                                    RETURNING id
                                    """), draft).query(UUID.class).single();
            return new ItService(new ItServiceId(id), draft);
        } catch (DuplicateKeyException e) {
            throw nameTaken(draft);
        }
    }

    @Override
    public ItService update(ItServiceId id, ItServiceDraft draft) {
        try {
            written(
                            jdbc.sql(
                                    "UPDATE services SET name = :name, description = :description, tier = :tier WHERE id = :id"),
                            draft)
                    .param("id", id.value())
                    .update();
            return new ItService(id, draft);
        } catch (DuplicateKeyException e) {
            throw nameTaken(draft);
        }
    }

    @Override
    public void delete(ItServiceId id) {
        jdbc.sql("DELETE FROM services WHERE id = :id").param("id", id.value()).update();
    }

    private static JdbcClient.StatementSpec written(JdbcClient.StatementSpec statement, ItServiceDraft draft) {
        return statement
                .param("name", draft.name())
                .param("description", draft.description())
                .param("tier", draft.tier().name());
    }

    private static ConflictException nameTaken(ItServiceDraft draft) {
        return new ConflictException("a service is already named " + draft.name());
    }

    private static ItService map(ResultSet rs, int row) throws SQLException {
        return new ItService(
                new ItServiceId(rs.getObject("id", UUID.class)),
                new ItServiceDraft(
                        rs.getString("name"), rs.getString("description"), ServiceTier.valueOf(rs.getString("tier"))));
    }
}
