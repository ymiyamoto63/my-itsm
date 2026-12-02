package com.example.backend.change.infrastructure;

import com.example.backend.change.application.ChangeRecords;
import com.example.backend.change.domain.ChangeRecord;
import com.example.backend.change.domain.ChangeType;
import com.example.backend.request.domain.RequestId;
import java.util.Optional;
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
        return jdbc.sql("SELECT emergency, rollback_plan FROM change_records WHERE request_id = :change")
                .param("change", change.value())
                .query((rs, row) -> new ChangeRecord(
                        rs.getBoolean("emergency") ? ChangeType.EMERGENCY : ChangeType.NORMAL,
                        rs.getString("rollback_plan")))
                .optional();
    }

    @Override
    public void save(RequestId change, ChangeRecord record) {
        jdbc.sql("""
                        INSERT INTO change_records (request_id, emergency, rollback_plan)
                        VALUES (:change, :emergency, :rollbackPlan)
                        ON CONFLICT (request_id) DO UPDATE
                        SET emergency = EXCLUDED.emergency,
                            rollback_plan = EXCLUDED.rollback_plan
                        """)
                .param("change", change.value())
                .param("emergency", record.type() == ChangeType.EMERGENCY)
                .param("rollbackPlan", record.rollbackPlan())
                .update();
    }
}
