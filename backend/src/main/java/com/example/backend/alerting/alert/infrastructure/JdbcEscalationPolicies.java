package com.example.backend.alerting.alert.infrastructure;

import com.example.backend.alerting.alert.application.EscalationPolicies;
import com.example.backend.alerting.alert.domain.EscalationPolicy;
import com.example.backend.alerting.alert.domain.EscalationStep;
import com.example.backend.alerting.alert.domain.EscalationTarget;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcEscalationPolicies implements EscalationPolicies {

    private final JdbcClient jdbc;

    JdbcEscalationPolicies(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public EscalationPolicy find(ItServiceId itService) {
        return new EscalationPolicy(jdbc.sql("""
                        SELECT after_minutes, target, user_id FROM escalation_steps
                        WHERE service_id = :itService ORDER BY position
                        """)
                .param("itService", itService.value())
                .query((rs, rowNum) -> {
                    UUID user = rs.getObject("user_id", UUID.class);
                    return new EscalationStep(
                            rs.getInt("after_minutes"),
                            EscalationTarget.valueOf(rs.getString("target")),
                            user == null ? null : new UserId(user));
                })
                .list());
    }

    @Override
    public void save(ItServiceId itService, EscalationPolicy policy) {
        jdbc.sql("DELETE FROM escalation_steps WHERE service_id = :itService")
                .param("itService", itService.value())
                .update();
        List<EscalationStep> steps = policy.steps();
        for (int position = 0; position < steps.size(); position++) {
            EscalationStep step = steps.get(position);
            jdbc.sql("""
                            INSERT INTO escalation_steps (service_id, position, after_minutes, target, user_id)
                            VALUES (:itService, :position, :afterMinutes, :target, :user)
                            """)
                    .param("itService", itService.value())
                    .param("position", position)
                    .param("afterMinutes", step.afterMinutes())
                    .param("target", step.target().name())
                    .param("user", step.user() == null ? null : step.user().value())
                    .update();
        }
    }
}
