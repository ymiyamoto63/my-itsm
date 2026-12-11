package com.example.backend.servicedesk.task.infrastructure;

import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.servicedesk.task.application.TaskTemplates;
import com.example.backend.servicedesk.task.domain.TaskTemplate;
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

    @Override
    public void releaseTeamsOfAnotherDepartment(ItServiceKey itService) {
        jdbc.sql("""
                        UPDATE request_type_tasks k SET team_id = NULL
                        FROM request_types type, services s, teams t
                        WHERE type.id = k.request_type_id AND s.id = type.service_id AND t.id = k.team_id
                          AND s.key = :itService AND t.department_id <> s.department_id
                        """).param("itService", itService.value()).update();
    }
}
