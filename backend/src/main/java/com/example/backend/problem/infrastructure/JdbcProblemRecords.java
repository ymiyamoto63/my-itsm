package com.example.backend.problem.infrastructure;

import com.example.backend.problem.application.ProblemRecords;
import com.example.backend.problem.domain.ProblemRecord;
import com.example.backend.request.domain.RequestId;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcProblemRecords implements ProblemRecords {

    private final JdbcClient jdbc;

    JdbcProblemRecords(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ProblemRecord> find(RequestId problem) {
        return jdbc.sql("SELECT root_cause, workaround, known_error FROM problem_records WHERE request_id = :problem")
                .param("problem", problem.value())
                .query((rs, row) -> new ProblemRecord(
                        rs.getString("root_cause"), rs.getString("workaround"), rs.getBoolean("known_error")))
                .optional();
    }

    @Override
    public void save(RequestId problem, ProblemRecord record) {
        jdbc.sql("""
                        INSERT INTO problem_records (request_id, root_cause, workaround, known_error)
                        VALUES (:problem, :rootCause, :workaround, :knownError)
                        ON CONFLICT (request_id) DO UPDATE
                        SET root_cause = EXCLUDED.root_cause,
                            workaround = EXCLUDED.workaround,
                            known_error = EXCLUDED.known_error
                        """)
                .param("problem", problem.value())
                .param("rootCause", record.rootCause())
                .param("workaround", record.workaround())
                .param("knownError", record.knownError())
                .update();
    }
}
