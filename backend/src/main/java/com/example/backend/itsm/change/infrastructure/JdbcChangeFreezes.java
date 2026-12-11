package com.example.backend.itsm.change.infrastructure;

import com.example.backend.itsm.change.application.ChangeFreezes;
import com.example.backend.itsm.change.domain.ChangeFreeze;
import com.example.backend.itsm.change.domain.ChangeFreezeId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcChangeFreezes implements ChangeFreezes {

    private final JdbcClient jdbc;

    JdbcChangeFreezes(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ChangeFreeze> findBetween(Instant from, Instant to) {
        return jdbc.sql("""
                        SELECT id, name, starts_at, ends_at FROM change_freezes
                        WHERE starts_at < :to AND ends_at > :from
                        ORDER BY starts_at, id
                        """)
                .param("from", at(from))
                .param("to", at(to))
                .query(JdbcChangeFreezes::freeze)
                .list();
    }

    @Override
    public Optional<ChangeFreeze> find(ChangeFreezeId id) {
        return jdbc.sql("SELECT id, name, starts_at, ends_at FROM change_freezes WHERE id = :id")
                .param("id", id.value())
                .query(JdbcChangeFreezes::freeze)
                .optional();
    }

    @Override
    public void add(ChangeFreeze freeze) {
        jdbc.sql("""
                        INSERT INTO change_freezes (id, name, starts_at, ends_at)
                        VALUES (:id, :name, :start, :end)
                        """)
                .param("id", freeze.id().value())
                .param("name", freeze.name())
                .param("start", at(freeze.start()))
                .param("end", at(freeze.end()))
                .update();
    }

    @Override
    public void remove(ChangeFreezeId id) {
        jdbc.sql("DELETE FROM change_freezes WHERE id = :id")
                .param("id", id.value())
                .update();
    }

    private static OffsetDateTime at(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private static ChangeFreeze freeze(ResultSet rs, int row) throws SQLException {
        return new ChangeFreeze(
                new ChangeFreezeId(rs.getObject("id", UUID.class)),
                rs.getString("name"),
                rs.getObject("starts_at", OffsetDateTime.class).toInstant(),
                rs.getObject("ends_at", OffsetDateTime.class).toInstant());
    }
}
