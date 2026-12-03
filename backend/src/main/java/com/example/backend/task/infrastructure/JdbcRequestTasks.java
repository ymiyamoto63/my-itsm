package com.example.backend.task.infrastructure;

import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.RequestId;
import com.example.backend.task.application.RequestTasks;
import com.example.backend.task.domain.RequestTask;
import com.example.backend.task.domain.TaskDraft;
import com.example.backend.task.domain.TaskId;
import com.example.backend.task.domain.TaskStatus;
import com.example.backend.team.domain.TeamId;
import com.example.backend.team.domain.TeamRef;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRequestTasks implements RequestTasks {

    private static final String SELECT = """
            SELECT t.id, t.title, t.status, t.created_at, t.completed_at,
                   t.team_id, team.name AS team_name,
                   t.assignee_id, assignee.display_name AS assignee_name,
                   t.created_by, creator.display_name AS creator_name
            FROM request_tasks t
            JOIN users creator ON creator.id = t.created_by
            LEFT JOIN users assignee ON assignee.id = t.assignee_id
            LEFT JOIN teams team ON team.id = t.team_id
            """;

    private final JdbcClient jdbc;

    JdbcRequestTasks(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<RequestTask> findFor(RequestId request) {
        return jdbc.sql(SELECT + " WHERE t.request_id = :request ORDER BY t.created_at, t.id")
                .param("request", request.value())
                .query(JdbcRequestTasks::map)
                .list();
    }

    @Override
    public int countFor(RequestId request) {
        return jdbc.sql("SELECT count(*) FROM request_tasks WHERE request_id = :request")
                .param("request", request.value())
                .query(Integer.class)
                .single();
    }

    @Override
    public Optional<RequestTask> find(RequestId request, TaskId id) {
        return jdbc.sql(SELECT + " WHERE t.request_id = :request AND t.id = :id")
                .param("request", request.value())
                .param("id", id.value())
                .query(JdbcRequestTasks::map)
                .optional();
    }

    @Override
    public TaskId insert(RequestId request, UserId creator, TaskDraft draft) {
        return new TaskId(jdbc.sql("""
                        INSERT INTO request_tasks (request_id, title, team_id, assignee_id, status, created_by)
                        VALUES (:request, :title, :team, :assignee, 'TODO', :creator)
                        RETURNING id
                        """)
                .param("request", request.value())
                .param("title", draft.title())
                .param("team", teamOf(draft))
                .param("assignee", assigneeOf(draft))
                .param("creator", creator.value())
                .query(UUID.class)
                .single());
    }

    @Override
    public void update(TaskId id, TaskDraft draft, TaskStatus status) {
        jdbc.sql("""
                        UPDATE request_tasks
                        SET title = :title, team_id = :team, assignee_id = :assignee, status = :status,
                            completed_at = CASE
                                WHEN :status <> 'DONE' THEN NULL
                                ELSE coalesce(completed_at, now())
                            END
                        WHERE id = :id
                        """)
                .param("id", id.value())
                .param("title", draft.title())
                .param("team", teamOf(draft))
                .param("assignee", assigneeOf(draft))
                .param("status", status.name())
                .update();
    }

    @Override
    public void delete(TaskId id) {
        jdbc.sql("DELETE FROM request_tasks WHERE id = :id")
                .param("id", id.value())
                .update();
    }

    private static RequestTask map(ResultSet rs, int row) throws SQLException {
        UUID team = rs.getObject("team_id", UUID.class);
        UUID assignee = rs.getObject("assignee_id", UUID.class);
        OffsetDateTime completedAt = rs.getObject("completed_at", OffsetDateTime.class);
        return new RequestTask(
                new TaskId(rs.getObject("id", UUID.class)),
                rs.getString("title"),
                team == null ? null : new TeamRef(new TeamId(team), rs.getString("team_name")),
                assignee == null ? null : new Participant(new UserId(assignee), rs.getString("assignee_name")),
                TaskStatus.valueOf(rs.getString("status")),
                new Participant(new UserId(rs.getObject("created_by", UUID.class)), rs.getString("creator_name")),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                completedAt == null ? null : completedAt.toInstant());
    }

    private static @Nullable UUID teamOf(TaskDraft draft) {
        TeamId team = draft.team();
        return team == null ? null : team.value();
    }

    private static @Nullable UUID assigneeOf(TaskDraft draft) {
        UserId assignee = draft.assignee();
        return assignee == null ? null : assignee.value();
    }
}
