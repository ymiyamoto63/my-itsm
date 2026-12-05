package com.example.backend.itsm.majorincident.infrastructure;

import com.example.backend.itsm.majorincident.application.MajorIncidents;
import com.example.backend.itsm.majorincident.domain.MajorIncident;
import com.example.backend.itsm.majorincident.domain.Review;
import com.example.backend.itsm.majorincident.domain.ReviewDraft;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcMajorIncidents implements MajorIncidents {

    private static final String SELECT = """
            SELECT p.key, r.number, m.declared_at, m.cause, m.actions, m.reviewed_at,
                   d.id AS declared_by, d.display_name AS declared_by_name,
                   v.id AS reviewed_by, v.display_name AS reviewed_by_name
            FROM major_incidents m
            JOIN service_requests r ON r.id = m.request_id
            JOIN support_desks p ON p.id = r.support_desk_id
            JOIN users d ON d.id = m.declared_by
            LEFT JOIN users v ON v.id = m.reviewed_by
            """;

    private final JdbcClient jdbc;

    JdbcMajorIncidents(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<MajorIncident> find(RequestId request) {
        return jdbc.sql(SELECT + " WHERE m.request_id = :request")
                .param("request", request.value())
                .query(JdbcMajorIncidents::map)
                .optional();
    }

    @Override
    public List<MajorIncident> findLatest(Set<SupportDeskKey> hidden, int limit) {
        return jdbc.sql(
                        SELECT
                                + " WHERE NOT (p.key = ANY(:hidden)) ORDER BY m.declared_at DESC, m.request_id DESC LIMIT :limit")
                .param("hidden", hidden.stream().map(SupportDeskKey::value).toArray(String[]::new))
                .param("limit", limit)
                .query(JdbcMajorIncidents::map)
                .list();
    }

    @Override
    public void declare(RequestId request, UserId by, Instant at) {
        jdbc.sql("""
                        INSERT INTO major_incidents (request_id, declared_by, declared_at)
                        VALUES (:request, :by, :at)
                        ON CONFLICT (request_id) DO NOTHING
                        """)
                .param("request", request.value())
                .param("by", by.value())
                .param("at", OffsetDateTime.ofInstant(at, ZoneOffset.UTC))
                .update();
    }

    @Override
    public void withdraw(RequestId request) {
        jdbc.sql("DELETE FROM major_incidents WHERE request_id = :request")
                .param("request", request.value())
                .update();
    }

    @Override
    public void review(RequestId request, ReviewDraft draft, UserId by, Instant at) {
        jdbc.sql("""
                        UPDATE major_incidents
                        SET cause = :cause, actions = :actions, reviewed_by = :by, reviewed_at = :at
                        WHERE request_id = :request
                        """)
                .param("request", request.value())
                .param("cause", draft.cause())
                .param("actions", draft.actions())
                .param("by", by.value())
                .param("at", OffsetDateTime.ofInstant(at, ZoneOffset.UTC))
                .update();
    }

    private static MajorIncident map(ResultSet rs, int row) throws SQLException {
        OffsetDateTime reviewedAt = rs.getObject("reviewed_at", OffsetDateTime.class);
        return new MajorIncident(
                new RequestKey(new SupportDeskKey(rs.getString("key")), rs.getInt("number")),
                new Participant(new UserId(rs.getObject("declared_by", UUID.class)), rs.getString("declared_by_name")),
                rs.getObject("declared_at", OffsetDateTime.class).toInstant(),
                reviewedAt == null
                        ? null
                        : new Review(
                                new ReviewDraft(rs.getString("cause"), rs.getString("actions")),
                                new Participant(
                                        new UserId(rs.getObject("reviewed_by", UUID.class)),
                                        rs.getString("reviewed_by_name")),
                                reviewedAt.toInstant()));
    }
}
