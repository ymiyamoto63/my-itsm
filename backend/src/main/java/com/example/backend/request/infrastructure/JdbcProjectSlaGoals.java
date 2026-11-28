package com.example.backend.request.infrastructure;

import com.example.backend.project.domain.ProjectId;
import com.example.backend.request.application.ProjectSlaGoals;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.SlaGoal;
import com.example.backend.request.domain.SlaGoals;
import com.example.backend.request.domain.SlaMetric;
import java.time.Duration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcProjectSlaGoals implements ProjectSlaGoals {

    private final JdbcClient jdbc;

    JdbcProjectSlaGoals(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public SlaGoals find(ProjectId project) {
        return new SlaGoals(jdbc.sql("""
                        SELECT metric, priority, target_minutes
                        FROM project_sla_goals
                        WHERE project_id = :project
                        """)
                .param("project", project.value())
                .query((rs, rowNum) -> new SlaGoal(
                        SlaMetric.valueOf(rs.getString("metric")),
                        Priority.valueOf(rs.getString("priority")),
                        Duration.ofMinutes(rs.getInt("target_minutes"))))
                .list());
    }

    @Override
    public void save(ProjectId project, SlaGoals goals) {
        jdbc.sql("DELETE FROM project_sla_goals WHERE project_id = :project")
                .param("project", project.value())
                .update();
        for (SlaGoal goal : goals.goals()) {
            jdbc.sql("""
                            INSERT INTO project_sla_goals (project_id, metric, priority, target_minutes)
                            VALUES (:project, :metric, :priority, :minutes)
                            """)
                    .param("project", project.value())
                    .param("metric", goal.metric().name())
                    .param("priority", goal.priority().name())
                    .param("minutes", goal.target().toMinutes())
                    .update();
        }
    }
}
