package com.example.backend.request.infrastructure;

import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.application.ProjectWorkflows;
import com.example.backend.request.domain.StatusCategory;
import com.example.backend.request.domain.StatusId;
import com.example.backend.request.domain.Workflow;
import com.example.backend.request.domain.WorkflowDraft;
import com.example.backend.request.domain.WorkflowStatus;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcProjectWorkflows implements ProjectWorkflows {

    private final JdbcClient jdbc;

    JdbcProjectWorkflows(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private record StatusRow(WorkflowStatus status, boolean initial) {}

    @Override
    public Workflow find(ProjectKey project) {
        List<StatusRow> rows = jdbc.sql("""
                        SELECT s.id, s.name, s.category, s.initial
                        FROM workflow_statuses s
                        JOIN service_projects p ON p.id = s.project_id
                        WHERE p.key = :project
                        ORDER BY s.position
                        """)
                .param("project", project.value())
                .query((rs, rowNum) -> new StatusRow(
                        new WorkflowStatus(
                                new StatusId(rs.getObject("id", UUID.class)),
                                rs.getString("name"),
                                StatusCategory.valueOf(rs.getString("category"))),
                        rs.getBoolean("initial")))
                .list();
        Set<Workflow.Transition> transitions = new HashSet<>(jdbc.sql("""
                        SELECT t.from_status_id, t.to_status_id
                        FROM workflow_transitions t
                        JOIN service_projects p ON p.id = t.project_id
                        WHERE p.key = :project
                        """)
                .param("project", project.value())
                .query((rs, rowNum) -> new Workflow.Transition(
                        new StatusId(rs.getObject("from_status_id", UUID.class)),
                        new StatusId(rs.getObject("to_status_id", UUID.class))))
                .list());
        StatusId initial = rows.stream()
                .filter(StatusRow::initial)
                .map(row -> row.status().id())
                .findFirst()
                .orElseThrow();
        return new Workflow(rows.stream().map(StatusRow::status).toList(), initial, transitions);
    }

    @Override
    public void save(ProjectId project, WorkflowDraft draft) {
        List<UUID> kept = draft.statuses().stream()
                .filter(status -> status.id() != null)
                .map(status -> status.id().value())
                .toList();
        int known = jdbc.sql("SELECT count(*) FROM workflow_statuses WHERE project_id = :project AND id = ANY(:kept)")
                .param("project", project.value())
                .param("kept", kept.toArray(UUID[]::new))
                .query(Integer.class)
                .single();
        if (known != kept.size()) {
            throw new InvalidInputException("a status belongs to another workflow");
        }
        jdbc.sql("DELETE FROM workflow_transitions WHERE project_id = :project")
                .param("project", project.value())
                .update();
        try {
            jdbc.sql("DELETE FROM workflow_statuses WHERE project_id = :project AND NOT id = ANY(:kept)")
                    .param("project", project.value())
                    .param("kept", kept.toArray(UUID[]::new))
                    .update();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("a status that requests are in cannot be removed");
        }
        jdbc.sql("UPDATE workflow_statuses SET initial = false, name = id::text WHERE project_id = :project")
                .param("project", project.value())
                .update();
        List<UUID> ids = new ArrayList<>();
        for (int position = 0; position < draft.statuses().size(); position++) {
            WorkflowDraft.StatusDraft status = draft.statuses().get(position);
            ids.add(jdbc.sql("""
                            INSERT INTO workflow_statuses (id, project_id, name, category, position, initial)
                            VALUES (COALESCE(:id, uuidv7()), :project, :name, :category, :position, :initial)
                            ON CONFLICT (id) DO UPDATE
                            SET name = EXCLUDED.name, category = EXCLUDED.category,
                                position = EXCLUDED.position, initial = EXCLUDED.initial
                            RETURNING id
                            """)
                    .param("id", status.id() == null ? null : status.id().value(), Types.OTHER)
                    .param("project", project.value())
                    .param("name", status.name())
                    .param("category", status.category().name())
                    .param("position", position)
                    .param("initial", position == draft.initial())
                    .query(UUID.class)
                    .single());
        }
        for (WorkflowDraft.TransitionDraft transition : draft.transitions()) {
            jdbc.sql("""
                            INSERT INTO workflow_transitions (project_id, from_status_id, to_status_id)
                            VALUES (:project, :from, :to)
                            """)
                    .param("project", project.value())
                    .param("from", ids.get(transition.from()))
                    .param("to", ids.get(transition.to()))
                    .update();
        }
    }
}
