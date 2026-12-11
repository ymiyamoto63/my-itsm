package com.example.backend.servicedesk.retention.infrastructure;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.retention.application.LegalHolds;
import com.example.backend.servicedesk.retention.domain.HeldTarget;
import com.example.backend.servicedesk.retention.domain.LegalHold;
import com.example.backend.servicedesk.retention.domain.LegalHoldId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcLegalHolds implements LegalHolds {

    private static final String SELECT = """
            SELECT h.id, h.company_id, company.name AS company_name, s.key AS service_key, r.number, r.summary,
                placer.display_name AS placed_by, h.placed_at
            FROM legal_holds h
            JOIN users placer ON placer.id = h.placed_by
            LEFT JOIN customer_companies company ON company.id = h.company_id
            LEFT JOIN service_requests r ON r.id = h.request_id
            LEFT JOIN services s ON s.id = r.service_id
            """;

    private final JdbcClient jdbc;

    JdbcLegalHolds(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<LegalHold> list() {
        return jdbc.sql(SELECT + "ORDER BY h.placed_at, h.id").query(this::map).list();
    }

    @Override
    public Optional<HeldTarget> company(CustomerCompanyId company) {
        return jdbc.sql("SELECT name FROM customer_companies WHERE id = :id")
                .param("id", company.value())
                .query((rs, row) -> (HeldTarget) new HeldTarget.Company(company, rs.getString("name")))
                .optional();
    }

    @Override
    public Optional<HeldTarget> request(RequestKey key) {
        return jdbc.sql("""
                        SELECT r.summary FROM service_requests r JOIN services s ON s.id = r.service_id
                        WHERE s.key = :itService AND r.number = :number
                        """)
                .param("itService", key.itService().value())
                .param("number", key.number())
                .query((rs, row) -> (HeldTarget) new HeldTarget.Request(key, rs.getString("summary")))
                .optional();
    }

    @Override
    public boolean place(HeldTarget target, UserId placedBy) {
        return switch (target) {
            case HeldTarget.Company company ->
                jdbc.sql("""
                                INSERT INTO legal_holds (company_id, placed_by) VALUES (:company, :placedBy)
                                ON CONFLICT DO NOTHING
                                """)
                                .param("company", company.id().value())
                                .param("placedBy", placedBy.value())
                                .update()
                        > 0;
            case HeldTarget.Request request ->
                jdbc.sql("""
                                INSERT INTO legal_holds (request_id, placed_by)
                                SELECT r.id, :placedBy FROM service_requests r JOIN services s ON s.id = r.service_id
                                WHERE s.key = :itService AND r.number = :number
                                ON CONFLICT DO NOTHING
                                """)
                                .param("itService", request.key().itService().value())
                                .param("number", request.key().number())
                                .param("placedBy", placedBy.value())
                                .update()
                        > 0;
        };
    }

    @Override
    public Optional<LegalHold> lift(LegalHoldId id) {
        Optional<LegalHold> hold = jdbc.sql(SELECT + "WHERE h.id = :id")
                .param("id", id.value())
                .query(this::map)
                .optional();
        hold.ifPresent(found -> jdbc.sql("DELETE FROM legal_holds WHERE id = :id")
                .param("id", id.value())
                .update());
        return hold;
    }

    private LegalHold map(ResultSet rs, int row) throws SQLException {
        UUID company = rs.getObject("company_id", UUID.class);
        HeldTarget target = company == null
                ? new HeldTarget.Request(
                        new RequestKey(new ItServiceKey(rs.getString("service_key")), rs.getInt("number")),
                        rs.getString("summary"))
                : new HeldTarget.Company(new CustomerCompanyId(company), rs.getString("company_name"));
        return new LegalHold(
                new LegalHoldId(rs.getObject("id", UUID.class)),
                target,
                rs.getString("placed_by"),
                rs.getObject("placed_at", OffsetDateTime.class).toInstant());
    }
}
