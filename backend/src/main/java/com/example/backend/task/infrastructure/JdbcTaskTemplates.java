package com.example.backend.task.infrastructure;

import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.task.application.TaskTemplates;
import com.example.backend.task.domain.TaskTemplate;
import com.example.backend.team.domain.TeamId;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcTaskTemplates implements TaskTemplates {

    private final JdbcClient jdbc;

    JdbcTaskTemplates(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<TaskTemplate> findFor(RequestTypeId type) {
        return jdbc.sql("SELECT title, team_id FROM request_type_tasks WHERE request_type_id = :type ORDER BY position")
                .param("type", type.value())
                .query((rs, row) -> {
                    UUID team = rs.getObject("team_id", UUID.class);
                    return new TaskTemplate(rs.getString("title"), team == null ? null : new TeamId(team));
                })
                .list();
    }

    @Override
    public void replace(RequestTypeId type, List<TaskTemplate> templates) {
        jdbc.sql("DELETE FROM request_type_tasks WHERE request_type_id = :type")
                .param("type", type.value())
                .update();
        for (int position = 0; position < templates.size(); position++) {
            TaskTemplate template = templates.get(position);
            TeamId team = template.team();
            jdbc.sql("""
                            INSERT INTO request_type_tasks (request_type_id, position, title, team_id)
                            VALUES (:type, :position, :title, :team)
                            """)
                    .param("type", type.value())
                    .param("position", position)
                    .param("title", template.title())
                    .param("team", team == null ? null : team.value())
                    .update();
        }
    }
}
