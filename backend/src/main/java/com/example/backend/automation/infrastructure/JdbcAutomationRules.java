package com.example.backend.automation.infrastructure;

import com.example.backend.automation.application.AutomationRules;
import com.example.backend.automation.domain.AutomationRule;
import com.example.backend.automation.domain.Conditions;
import com.example.backend.automation.domain.RuleAction;
import com.example.backend.automation.domain.RuleDraft;
import com.example.backend.automation.domain.RuleId;
import com.example.backend.automation.domain.RuleRun;
import com.example.backend.automation.domain.Trigger;
import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.StatusId;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
class JdbcAutomationRules implements AutomationRules {

    private static final String COLUMNS = "id, name, enabled, fires_on, conditions, actions";
    private static final TypeReference<List<ActionRow>> ACTION_ROWS = new TypeReference<>() {};
    private static final int RECENT_RUNS = 20;

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcAutomationRules(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    private record ConditionsRow(List<UUID> requestTypes, List<Priority> priorities, List<UUID> statuses) {}

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
    @JsonSubTypes({
        @JsonSubTypes.Type(value = AssignRow.class, name = "ASSIGN"),
        @JsonSubTypes.Type(value = SetPriorityRow.class, name = "SET_PRIORITY"),
        @JsonSubTypes.Type(value = MoveToRow.class, name = "MOVE_TO"),
        @JsonSubTypes.Type(value = CommentRow.class, name = "COMMENT")
    })
    private sealed interface ActionRow {}

    private record AssignRow(@Nullable UUID assignee) implements ActionRow {}

    private record SetPriorityRow(Priority priority) implements ActionRow {}

    private record MoveToRow(UUID status) implements ActionRow {}

    private record CommentRow(String body, boolean internal) implements ActionRow {}

    @Override
    public List<AutomationRule> findByProject(ProjectId project) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM automation_rules WHERE project_id = :project ORDER BY created_at")
                .param("project", project.value())
                .query(this::rule)
                .list();
    }

    @Override
    public List<AutomationRule> findEnabled(ProjectKey project, Trigger trigger) {
        return jdbc.sql("SELECT " + COLUMNS + """
                         FROM automation_rules
                        WHERE enabled AND fires_on = :trigger
                          AND project_id = (SELECT id FROM service_projects WHERE key = :project)
                        ORDER BY created_at
                        """)
                .param("trigger", trigger.name())
                .param("project", project.value())
                .query(this::rule)
                .list();
    }

    @Override
    public Optional<AutomationRule> find(ProjectId project, RuleId id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM automation_rules WHERE project_id = :project AND id = :id")
                .param("project", project.value())
                .param("id", id.value())
                .query(this::rule)
                .optional();
    }

    @Override
    public AutomationRule insert(ProjectId project, RuleDraft draft) {
        return jdbc.sql("""
                        INSERT INTO automation_rules (project_id, name, enabled, fires_on, conditions, actions)
                        VALUES (:project, :name, :enabled, :trigger, CAST(:conditions AS jsonb), CAST(:actions AS jsonb))
                        RETURNING\s""" + COLUMNS)
                .param("project", project.value())
                .params(draftParams(draft))
                .query(this::rule)
                .single();
    }

    @Override
    public Optional<AutomationRule> update(ProjectId project, RuleId id, RuleDraft draft) {
        return jdbc.sql("""
                        UPDATE automation_rules
                           SET name = :name, enabled = :enabled, fires_on = :trigger,
                               conditions = CAST(:conditions AS jsonb), actions = CAST(:actions AS jsonb)
                         WHERE project_id = :project AND id = :id
                        RETURNING\s""" + COLUMNS)
                .param("project", project.value())
                .param("id", id.value())
                .params(draftParams(draft))
                .query(this::rule)
                .optional();
    }

    @Override
    public boolean delete(ProjectId project, RuleId id) {
        return jdbc.sql("DELETE FROM automation_rules WHERE project_id = :project AND id = :id")
                        .param("project", project.value())
                        .param("id", id.value())
                        .update()
                > 0;
    }

    @Override
    public void recordRun(RuleId rule, RequestId request, RuleRun.Outcome outcome, String detail) {
        jdbc.sql("INSERT INTO automation_runs (rule_id, request_id, outcome, detail)"
                        + " VALUES (:rule, :request, :outcome, :detail)")
                .param("rule", rule.value())
                .param("request", request.value())
                .param("outcome", outcome.name())
                .param("detail", detail)
                .update();
    }

    @Override
    public List<RuleRun> recentRuns(RuleId rule) {
        return jdbc.sql("""
                        SELECT p.key AS project_key, r.number, run.outcome, run.detail, run.created_at
                          FROM automation_runs run
                          JOIN service_requests r ON r.id = run.request_id
                          JOIN service_projects p ON p.id = r.project_id
                         WHERE run.rule_id = :rule
                         ORDER BY run.created_at DESC
                         LIMIT :limit
                        """)
                .param("rule", rule.value())
                .param("limit", RECENT_RUNS)
                .query((rs, row) -> new RuleRun(
                        new RequestKey(new ProjectKey(rs.getString("project_key")), rs.getInt("number")),
                        RuleRun.Outcome.valueOf(rs.getString("outcome")),
                        rs.getString("detail"),
                        rs.getObject("created_at", OffsetDateTime.class).toInstant()))
                .list();
    }

    private Map<String, Object> draftParams(RuleDraft draft) {
        Conditions conditions = draft.conditions();
        return Map.of(
                "name", draft.name(),
                "enabled", draft.enabled(),
                "trigger", draft.trigger().name(),
                "conditions",
                        json.writeValueAsString(new ConditionsRow(
                                conditions.requestTypes().stream()
                                        .map(RequestTypeId::value)
                                        .sorted()
                                        .toList(),
                                conditions.priorities().stream().sorted().toList(),
                                conditions.statuses().stream()
                                        .map(StatusId::value)
                                        .sorted()
                                        .toList())),
                "actions",
                        json.writerFor(ACTION_ROWS)
                                .writeValueAsString(draft.actions().stream()
                                        .map(JdbcAutomationRules::row)
                                        .toList()));
    }

    private static ActionRow row(RuleAction action) {
        return switch (action) {
            case RuleAction.Assign(var assignee) -> new AssignRow(assignee == null ? null : assignee.value());
            case RuleAction.SetPriority(var priority) -> new SetPriorityRow(priority);
            case RuleAction.MoveTo(var status) -> new MoveToRow(status.value());
            case RuleAction.Comment(var body, var internal) -> new CommentRow(body, internal);
        };
    }

    private static RuleAction action(ActionRow row) {
        return switch (row) {
            case AssignRow(var assignee) -> new RuleAction.Assign(assignee == null ? null : new UserId(assignee));
            case SetPriorityRow(var priority) -> new RuleAction.SetPriority(priority);
            case MoveToRow(var status) -> new RuleAction.MoveTo(new StatusId(status));
            case CommentRow(var body, var internal) -> new RuleAction.Comment(body, internal);
        };
    }

    private AutomationRule rule(ResultSet rs, int row) throws SQLException {
        ConditionsRow conditions = json.readValue(rs.getString("conditions"), ConditionsRow.class);
        return new AutomationRule(
                new RuleId(rs.getObject("id", UUID.class)),
                rs.getString("name"),
                rs.getBoolean("enabled"),
                Trigger.valueOf(rs.getString("fires_on")),
                new Conditions(
                        conditions.requestTypes().stream()
                                .map(RequestTypeId::new)
                                .collect(Collectors.toSet()),
                        Set.copyOf(conditions.priorities()),
                        conditions.statuses().stream().map(StatusId::new).collect(Collectors.toSet())),
                json.readValue(rs.getString("actions"), ACTION_ROWS).stream()
                        .map(JdbcAutomationRules::action)
                        .toList());
    }
}
