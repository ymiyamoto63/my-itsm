package com.example.backend.alerting.alert.infrastructure;

import com.example.backend.alerting.alert.application.EscalationPolicies;
import com.example.backend.alerting.alert.domain.EscalationPolicy;
import com.example.backend.alerting.alert.domain.EscalationStep;
import com.example.backend.alerting.alert.domain.EscalationTarget;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.UserId;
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
    public EscalationPolicy find(DepartmentId department) {
        return new EscalationPolicy(jdbc.sql("""
                        SELECT after_minutes, target, user_id FROM escalation_steps
                        WHERE department_id = :department ORDER BY position
                        """)
                .param("department", department.value())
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
    public void save(DepartmentId department, EscalationPolicy policy) {
        jdbc.sql("DELETE FROM escalation_steps WHERE department_id = :department")
                .param("department", department.value())
                .update();
        List<EscalationStep> steps = policy.steps();
        for (int position = 0; position < steps.size(); position++) {
            EscalationStep step = steps.get(position);
            jdbc.sql("""
                            INSERT INTO escalation_steps (department_id, position, after_minutes, target, user_id)
                            VALUES (:department, :position, :afterMinutes, :target, :user)
                            """)
                    .param("department", department.value())
                    .param("position", position)
                    .param("afterMinutes", step.afterMinutes())
                    .param("target", step.target().name())
                    .param("user", step.user() == null ? null : step.user().value())
                    .update();
        }
    }
}
