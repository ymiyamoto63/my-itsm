package com.example.backend.itsm.change.infrastructure;

import com.example.backend.itsm.change.application.ChangeRecords;
import com.example.backend.itsm.change.domain.ChangePlan;
import com.example.backend.itsm.change.domain.ChangeRecord;
import com.example.backend.itsm.change.domain.ChangeResult;
import com.example.backend.itsm.change.domain.ChangeReview;
import com.example.backend.itsm.change.domain.ChangeType;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.servicedesk.request.domain.ChangeRisk;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcChangeRecords implements ChangeRecords {

    private final JdbcClient jdbc;

    JdbcChangeRecords(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ChangeRecord> find(RequestId change) {
        return jdbc.sql("""
                        SELECT emergency, risk, planned_start, planned_end, rollback_plan, result, review_notes
                        FROM change_records WHERE request_id = :change
                        """)
                .param("change", change.value())
                .query(JdbcChangeRecords::record)
                .optional();
    }

    @Override
    public Map<RequestId, ChangeResult> findResults(List<RequestId> changes) {
        if (changes.isEmpty()) {
            return Map.of();
        }
        return jdbc
                .sql("""
                        SELECT request_id, result FROM change_records
                        WHERE request_id = ANY(:changes) AND result IS NOT NULL
                        """)
                .param("changes", changes.stream().map(RequestId::value).toArray(UUID[]::new))
                .query((rs, row) -> Map.entry(
                        new RequestId(rs.getObject("request_id", UUID.class)),
                        ChangeResult.valueOf(rs.getString("result"))))
                .list()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @Override
    public void delete(RequestId change) {
        jdbc.sql("DELETE FROM change_records WHERE request_id = :change")
                .param("change", change.value())
                .update();
    }

    @Override
    public void save(RequestId change, ChangeRecord record) {
        ChangePlan plan = record.plan();
        jdbc.sql("""
                        INSERT INTO change_records
                            (request_id, emergency, risk, planned_start, planned_end, rollback_plan)
                        VALUES (:change, :emergency, :risk, :start, :end, :rollbackPlan)
                        ON CONFLICT (request_id) DO UPDATE
                        SET emergency = EXCLUDED.emergency,
                            risk = EXCLUDED.risk,
                            planned_start = EXCLUDED.planned_start,
                            planned_end = EXCLUDED.planned_end,
                            rollback_plan = EXCLUDED.rollback_plan
                        """)
                .param("change", change.value())
                .param("emergency", record.type() == ChangeType.EMERGENCY)
                .param("risk", plan == null ? null : plan.risk().name())
                .param("start", plan == null ? null : OffsetDateTime.ofInstant(plan.start(), ZoneOffset.UTC))
                .param("end", plan == null ? null : OffsetDateTime.ofInstant(plan.end(), ZoneOffset.UTC))
                .param("rollbackPlan", record.rollbackPlan())
                .update();
    }

    @Override
    public void saveReview(RequestId change, ChangeReview review) {
        jdbc.sql("""
                        INSERT INTO change_records (request_id, emergency, rollback_plan, result, review_notes)
                        VALUES (:change, false, '', :result, :notes)
                        ON CONFLICT (request_id) DO UPDATE
                        SET result = EXCLUDED.result,
                            review_notes = EXCLUDED.review_notes
                        """)
                .param("change", change.value())
                .param("result", review.result().name())
                .param("notes", review.notes())
                .update();
    }

    @Override
    public Map<RequestKey, ChangePlan> findPlannedBetween(Instant from, Instant to) {
        Map<RequestKey, ChangePlan> plans = new LinkedHashMap<>();
        jdbc.sql("""
                        SELECT d.key, r.number, c.risk, c.planned_start, c.planned_end
                        FROM change_records c
                        JOIN service_requests r ON r.id = c.request_id
                        JOIN services d ON d.id = r.service_id
                        WHERE c.planned_start < :to AND c.planned_end > :from
                        ORDER BY c.planned_start, r.id
                        """)
                .param("from", OffsetDateTime.ofInstant(from, ZoneOffset.UTC))
                .param("to", OffsetDateTime.ofInstant(to, ZoneOffset.UTC))
                .query(rs -> {
                    plans.put(
                            new RequestKey(new ItServiceKey(rs.getString("key")), rs.getInt("number")),
                            Objects.requireNonNull(plan(rs)));
                });
        return plans;
    }

    private static @Nullable ChangePlan plan(ResultSet rs) throws SQLException {
        String risk = rs.getString("risk");
        return risk == null
                ? null
                : new ChangePlan(
                        ChangeRisk.valueOf(risk),
                        rs.getObject("planned_start", OffsetDateTime.class).toInstant(),
                        rs.getObject("planned_end", OffsetDateTime.class).toInstant());
    }

    private static ChangeRecord record(ResultSet rs, int row) throws SQLException {
        String result = rs.getString("result");
        return new ChangeRecord(
                rs.getBoolean("emergency") ? ChangeType.EMERGENCY : ChangeType.NORMAL,
                plan(rs),
                rs.getString("rollback_plan"),
                result == null ? null : new ChangeReview(ChangeResult.valueOf(result), rs.getString("review_notes")));
    }
}
