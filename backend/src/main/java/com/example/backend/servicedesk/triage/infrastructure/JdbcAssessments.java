package com.example.backend.servicedesk.triage.infrastructure;

import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.triage.application.Assessments;
import com.example.backend.servicedesk.triage.domain.Assessment;
import com.example.backend.servicedesk.triage.domain.ImpactLevel;
import com.example.backend.servicedesk.triage.domain.Urgency;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcAssessments implements Assessments {

    private final JdbcClient jdbc;

    JdbcAssessments(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Assessment> find(RequestId request) {
        return jdbc.sql("SELECT impact, urgency FROM request_assessments WHERE request_id = :request")
                .param("request", request.value())
                .query((rs, row) -> new Assessment(
                        ImpactLevel.valueOf(rs.getString("impact")), Urgency.valueOf(rs.getString("urgency"))))
                .optional();
    }

    @Override
    public void save(RequestId request, Assessment assessment) {
        var _ = jdbc.sql("""
                        INSERT INTO request_assessments (request_id, impact, urgency)
                        VALUES (:request, :impact, :urgency)
                        ON CONFLICT (request_id) DO UPDATE SET impact = EXCLUDED.impact, urgency = EXCLUDED.urgency
                        """)
                .param("request", request.value())
                .param("impact", assessment.impact().name())
                .param("urgency", assessment.urgency().name())
                .update();
    }
}
