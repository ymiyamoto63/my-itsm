package com.example.backend.integration.automation.infrastructure;

import com.example.backend.integration.automation.application.AutomationRules;
import com.example.backend.integration.automation.domain.AssigneePresence;
import com.example.backend.integration.automation.domain.AutomationRule;
import com.example.backend.integration.automation.domain.ChatService;
import com.example.backend.integration.automation.domain.Conditions;
import com.example.backend.integration.automation.domain.RuleAction;
import com.example.backend.integration.automation.domain.RuleDraft;
import com.example.backend.integration.automation.domain.RuleId;
import com.example.backend.integration.automation.domain.RuleRun;
import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.supportdesk.domain.WorkCategory;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.servicedesk.request.domain.Label;
import com.example.backend.servicedesk.request.domain.Labels;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.net.URI;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Duration;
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

    private static final String COLUMNS = "id, name, enabled, fires_on, wait_minutes, conditions, actions";
    private static final TypeReference<List<ActionRow>> ACTION_ROWS = new TypeReference<>() {};
    private static final int RECENT_RUNS = 20;
    private static final String REQUESTS_OF_RULE = """
            SELECT p.key AS support_desk_key, r.number
              FROM automation_rules rule
              JOIN service_requests r ON r.support_desk_id = rule.support_desk_id
              JOIN support_desks p ON p.id = r.support_desk_id
              JOIN workflow_statuses status ON status.id = r.status_id
             WHERE rule.id = :rule
            """;

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcAutomationRules(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    private record ConditionsRow(
            List<UUID> requestTypes,
            List<Priority> priorities,
            List<UUID> statuses,
            List<WorkCategory> workCategories,
            List<String> labels,
            AssigneePresence assignee) {}

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
    @JsonSubTypes({
        @JsonSubTypes.Type(value = AssignRow.class, name = "ASSIGN"),
        @JsonSubTypes.Type(value = SetPriorityRow.class, name = "SET_PRIORITY"),
        @JsonSubTypes.Type(value = MoveToRow.class, name = "MOVE_TO"),
        @JsonSubTypes.Type(value = AddLabelRow.class, name = "ADD_LABEL"),
        @JsonSubTypes.Type(value = RemoveLabelRow.class, name = "REMOVE_LABEL"),
        @JsonSubTypes.Type(value = HandOverRow.class, name = "HAND_OVER"),
        @JsonSubTypes.Type(value = CommentRow.class, name = "COMMENT"),
        @JsonSubTypes.Type(value = NotifyRow.class, name = "NOTIFY"),
        @JsonSubTypes.Type(value = WebhookRow.class, name = "WEBHOOK"),
        @JsonSubTypes.Type(value = ChatRow.class, name = "CHAT")
    })
    private sealed interface ActionRow {}

    private record AssignRow(@Nullable UUID assignee) implements ActionRow {}

    private record SetPriorityRow(Priority priority) implements ActionRow {}

    private record MoveToRow(UUID status) implements ActionRow {}

    private record AddLabelRow(String label) implements ActionRow {}

    private record RemoveLabelRow(String label) implements ActionRow {}

    private record HandOverRow(UUID team) implements ActionRow {}

    private record CommentRow(String body, boolean internal) implements ActionRow {}

    private record NotifyRow(
            RuleAction.Recipient recipient, @Nullable String address, String subject, String body)
            implements ActionRow {}

    private record WebhookRow(String url) implements ActionRow {}

    private record ChatRow(ChatService service, String url, String message) implements ActionRow {}

    @Override
    public List<AutomationRule> findBySupportDesk(SupportDeskId supportDesk) {
        return jdbc.sql("SELECT " + COLUMNS
                        + " FROM automation_rules WHERE support_desk_id = :supportDesk ORDER BY created_at")
                .param("supportDesk", supportDesk.value())
                .query(this::rule)
                .list();
    }

    @Override
    public List<AutomationRule> findEnabled(SupportDeskKey supportDesk, Trigger trigger) {
        return jdbc.sql("SELECT " + COLUMNS + """
                         FROM automation_rules
                        WHERE enabled AND fires_on = :trigger
                          AND support_desk_id = (SELECT id FROM support_desks WHERE key = :supportDesk)
                        ORDER BY created_at
                        """)
                .param("trigger", trigger.name())
                .param("supportDesk", supportDesk.value())
                .query(this::rule)
                .list();
    }

    @Override
    public List<AutomationRule> findEnabledTimed() {
        return jdbc.sql("SELECT " + COLUMNS
                        + " FROM automation_rules WHERE enabled AND wait_minutes IS NOT NULL ORDER BY created_at")
                .query(this::rule)
                .list();
    }

    @Override
    public List<RequestKey> idleRequests(AutomationRule rule) {
        return jdbc.sql(REQUESTS_OF_RULE + """
                           AND status.category <> 'CLOSED'
                           AND r.updated_at <= now() - make_interval(mins => rule.wait_minutes)
                           AND NOT EXISTS (SELECT 1 FROM automation_runs run
                                            WHERE run.rule_id = rule.id AND run.request_id = r.id
                                              AND run.created_at >= r.updated_at)
                         ORDER BY r.updated_at
                        """)
                .param("rule", rule.id().value())
                .query(JdbcAutomationRules::requestKey)
                .list();
    }

    @Override
    public List<RequestKey> unhandledOpenRequests(AutomationRule rule) {
        return jdbc.sql(REQUESTS_OF_RULE + """
                           AND status.category NOT IN ('RESOLVED', 'CLOSED')
                           AND NOT EXISTS (SELECT 1 FROM automation_runs run
                                            WHERE run.rule_id = rule.id AND run.request_id = r.id)
                         ORDER BY r.created_at
                        """)
                .param("rule", rule.id().value())
                .query(JdbcAutomationRules::requestKey)
                .list();
    }

    private static RequestKey requestKey(ResultSet rs, int row) throws SQLException {
        return new RequestKey(new SupportDeskKey(rs.getString("support_desk_key")), rs.getInt("number"));
    }

    @Override
    public Optional<AutomationRule> find(SupportDeskId supportDesk, RuleId id) {
        return jdbc.sql("SELECT " + COLUMNS
                        + " FROM automation_rules WHERE support_desk_id = :supportDesk AND id = :id")
                .param("supportDesk", supportDesk.value())
                .param("id", id.value())
                .query(this::rule)
                .optional();
    }

    @Override
    public AutomationRule insert(SupportDeskId supportDesk, RuleDraft draft) {
        return jdbc.sql("""
                        INSERT INTO automation_rules (support_desk_id, name, enabled, fires_on, wait_minutes, conditions, actions)
                        VALUES (:supportDesk, :name, :enabled, :trigger, :wait,
                                CAST(:conditions AS jsonb), CAST(:actions AS jsonb))
                        RETURNING\s""" + COLUMNS)
                .param("supportDesk", supportDesk.value())
                .params(draftParams(draft))
                .param("wait", draft.delay() == null ? null : draft.delay().toMinutes(), Types.INTEGER)
                .query(this::rule)
                .single();
    }

    @Override
    public Optional<AutomationRule> update(SupportDeskId supportDesk, RuleId id, RuleDraft draft) {
        return jdbc.sql("""
                        UPDATE automation_rules
                           SET name = :name, enabled = :enabled, fires_on = :trigger, wait_minutes = :wait,
                               conditions = CAST(:conditions AS jsonb), actions = CAST(:actions AS jsonb)
                         WHERE support_desk_id = :supportDesk AND id = :id
                        RETURNING\s""" + COLUMNS)
                .param("supportDesk", supportDesk.value())
                .param("id", id.value())
                .params(draftParams(draft))
                .param("wait", draft.delay() == null ? null : draft.delay().toMinutes(), Types.INTEGER)
                .query(this::rule)
                .optional();
    }

    @Override
    public void delete(SupportDeskId supportDesk, RuleId id) {
        jdbc.sql("DELETE FROM automation_rules WHERE support_desk_id = :supportDesk AND id = :id")
                .param("supportDesk", supportDesk.value())
                .param("id", id.value())
                .update();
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
                        SELECT p.key AS support_desk_key, r.number, run.outcome, run.detail, run.created_at
                          FROM automation_runs run
                          JOIN service_requests r ON r.id = run.request_id
                          JOIN support_desks p ON p.id = r.support_desk_id
                         WHERE run.rule_id = :rule
                         ORDER BY run.created_at DESC
                         LIMIT :limit
                        """)
                .param("rule", rule.value())
                .param("limit", RECENT_RUNS)
                .query((rs, row) -> new RuleRun(
                        requestKey(rs, row),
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
                                        .toList(),
                                conditions.workCategories().stream().sorted().toList(),
                                conditions.labels().names(),
                                conditions.assignee())),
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
            case RuleAction.AddLabel(var label) -> new AddLabelRow(label.value());
            case RuleAction.RemoveLabel(var label) -> new RemoveLabelRow(label.value());
            case RuleAction.HandOver(var team) -> new HandOverRow(team.value());
            case RuleAction.Comment(var body, var internal) -> new CommentRow(body, internal);
            case RuleAction.Notify(var recipient, var address, var subject, var body) ->
                new NotifyRow(recipient, address == null ? null : address.value(), subject, body);
            case RuleAction.CallWebhook(var url) -> new WebhookRow(url.toString());
            case RuleAction.PostToChat(var service, var url, var message) ->
                new ChatRow(service, url.toString(), message);
        };
    }

    private static RuleAction action(ActionRow row) {
        return switch (row) {
            case AssignRow(var assignee) -> new RuleAction.Assign(assignee == null ? null : new UserId(assignee));
            case SetPriorityRow(var priority) -> new RuleAction.SetPriority(priority);
            case MoveToRow(var status) -> new RuleAction.MoveTo(new StatusId(status));
            case AddLabelRow(var label) -> new RuleAction.AddLabel(new Label(label));
            case RemoveLabelRow(var label) -> new RuleAction.RemoveLabel(new Label(label));
            case HandOverRow(var team) -> new RuleAction.HandOver(new TeamId(team));
            case CommentRow(var body, var internal) -> new RuleAction.Comment(body, internal);
            case NotifyRow(var recipient, var address, var subject, var body) ->
                new RuleAction.Notify(recipient, address == null ? null : new EmailAddress(address), subject, body);
            case WebhookRow(var url) -> new RuleAction.CallWebhook(URI.create(url));
            case ChatRow(var service, var url, var message) ->
                new RuleAction.PostToChat(service, URI.create(url), message);
        };
    }

    private static @Nullable Duration waitOf(@Nullable Integer minutes) {
        return minutes == null ? null : Duration.ofMinutes(minutes);
    }

    private AutomationRule rule(ResultSet rs, int row) throws SQLException {
        ConditionsRow conditions = json.readValue(rs.getString("conditions"), ConditionsRow.class);
        return new AutomationRule(
                new RuleId(rs.getObject("id", UUID.class)),
                rs.getString("name"),
                rs.getBoolean("enabled"),
                Trigger.valueOf(rs.getString("fires_on")),
                waitOf(rs.getObject("wait_minutes", Integer.class)),
                new Conditions(
                        conditions.requestTypes().stream()
                                .map(RequestTypeId::new)
                                .collect(Collectors.toSet()),
                        Set.copyOf(conditions.priorities()),
                        conditions.statuses().stream().map(StatusId::new).collect(Collectors.toSet()),
                        Set.copyOf(conditions.workCategories()),
                        Labels.of(conditions.labels()),
                        conditions.assignee()),
                json.readValue(rs.getString("actions"), ACTION_ROWS).stream()
                        .map(JdbcAutomationRules::action)
                        .toList());
    }
}
