package com.example.backend.integration.automation.infrastructure;

import com.example.backend.integration.automation.application.AutomationRules;
import com.example.backend.integration.automation.application.WaitingRequest;
import com.example.backend.integration.automation.domain.AssigneePresence;
import com.example.backend.integration.automation.domain.AutomationRule;
import com.example.backend.integration.automation.domain.ChatService;
import com.example.backend.integration.automation.domain.Conditions;
import com.example.backend.integration.automation.domain.Delay;
import com.example.backend.integration.automation.domain.RuleAction;
import com.example.backend.integration.automation.domain.RuleDraft;
import com.example.backend.integration.automation.domain.RuleId;
import com.example.backend.integration.automation.domain.RuleRun;
import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.itservice.domain.WorkCategory;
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
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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

    private static final String COLUMNS = "id, name, enabled, fires_on, delay_amount, delay_unit, conditions, actions";
    private static final TypeReference<List<ActionRow>> ACTION_ROWS = new TypeReference<>() {};
    private static final int RECENT_RUNS = 20;
    private static final String REQUESTS_OF_RULE = """
            SELECT p.key AS service_key, r.number
              FROM automation_rules rule
              JOIN service_requests r ON r.service_id = rule.service_id
              JOIN services p ON p.id = r.service_id
              JOIN workflow_statuses status ON status.id = r.status_id
             WHERE rule.id = :rule
            """;

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final Clock clock;

    JdbcAutomationRules(JdbcClient jdbc, JsonMapper json, Clock clock) {
        this.jdbc = jdbc;
        this.json = json;
        this.clock = clock;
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
    public List<AutomationRule> findByItService(ItServiceId itService) {
        return jdbc.sql("SELECT " + COLUMNS
                        + " FROM automation_rules WHERE service_id = :itService ORDER BY created_at")
                .param("itService", itService.value())
                .query(this::rule)
                .list();
    }

    @Override
    public List<AutomationRule> findEnabled(ItServiceKey itService, Trigger trigger) {
        return jdbc.sql("SELECT " + COLUMNS + """
                         FROM automation_rules
                        WHERE enabled AND fires_on = :trigger
                          AND service_id = (SELECT id FROM services WHERE key = :itService)
                        ORDER BY created_at
                        """)
                .param("trigger", trigger.name())
                .param("itService", itService.value())
                .query(this::rule)
                .list();
    }

    @Override
    public List<AutomationRule> findEnabledTimed() {
        return jdbc.sql("SELECT " + COLUMNS
                        + " FROM automation_rules WHERE enabled AND delay_amount IS NOT NULL ORDER BY created_at")
                .query(this::rule)
                .list();
    }

    @Override
    public List<WaitingRequest> waitingRequests(AutomationRule rule) {
        return jdbc.sql("""
                        WITH waiting AS (
                            SELECT p.key AS service_key, r.number, r.id, r.service_id, rule.delay_amount, rule.delay_unit,
                                   COALESCE((SELECT max(a.created_at) FROM request_activity a
                                              LEFT JOIN request_comments c ON c.activity_id = a.id
                                              WHERE a.request_id = r.id
                                                AND (a.kind IN ('STATUS_CHANGED', 'MOVED')
                                                     OR (rule.fires_on = 'REQUEST_IDLE' AND a.kind = 'COMMENTED'
                                                         AND NOT c.internal
                                                         AND c.reply_review IS DISTINCT FROM 'PENDING'
                                                         AND c.reply_review IS DISTINCT FROM 'DECLINED'))),
                                            r.created_at) AS since
                              FROM automation_rules rule
                              JOIN service_requests r ON r.service_id = rule.service_id
                              JOIN services p ON p.id = r.service_id
                              JOIN workflow_statuses status ON status.id = r.status_id
                             WHERE rule.id = :rule AND status.category <> 'CLOSED'
                        )
                        SELECT service_key, number, service_id, since
                          FROM waiting w
                         WHERE w.since <= :now - make_interval(mins => :shortestMinutes)
                           AND NOT EXISTS (SELECT 1 FROM automation_runs run
                                            WHERE run.rule_id = :rule AND run.request_id = w.id
                                              AND run.created_at >= w.since)
                         ORDER BY w.since
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("rule", rule.id().value())
                .param(
                        "shortestMinutes",
                        Math.toIntExact(
                                Objects.requireNonNull(rule.delay()).atLeast().toMinutes()))
                .query((rs, row) -> new WaitingRequest(
                        requestKey(rs, row),
                        new ItServiceId(rs.getObject("service_id", UUID.class)),
                        rs.getObject("since", OffsetDateTime.class).toInstant()))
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
        return new RequestKey(new ItServiceKey(rs.getString("service_key")), rs.getInt("number"));
    }

    @Override
    public Optional<AutomationRule> find(ItServiceId itService, RuleId id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM automation_rules WHERE service_id = :itService AND id = :id")
                .param("itService", itService.value())
                .param("id", id.value())
                .query(this::rule)
                .optional();
    }

    @Override
    public AutomationRule insert(ItServiceId itService, RuleDraft draft) {
        return jdbc.sql("""
                        INSERT INTO automation_rules
                            (service_id, name, enabled, fires_on, delay_amount, delay_unit, conditions, actions)
                        VALUES (:itService, :name, :enabled, :trigger, :delayAmount, :delayUnit,
                                CAST(:conditions AS jsonb), CAST(:actions AS jsonb))
                        RETURNING\s""" + COLUMNS)
                .param("itService", itService.value())
                .params(draftParams(draft))
                .param("delayAmount", amountOf(draft.delay()), Types.INTEGER)
                .param("delayUnit", unitOf(draft.delay()), Types.VARCHAR)
                .query(this::rule)
                .single();
    }

    @Override
    public Optional<AutomationRule> update(ItServiceId itService, RuleId id, RuleDraft draft) {
        return jdbc.sql("""
                        UPDATE automation_rules
                           SET name = :name, enabled = :enabled, fires_on = :trigger,
                               delay_amount = :delayAmount, delay_unit = :delayUnit,
                               conditions = CAST(:conditions AS jsonb), actions = CAST(:actions AS jsonb)
                         WHERE service_id = :itService AND id = :id
                        RETURNING\s""" + COLUMNS)
                .param("itService", itService.value())
                .param("id", id.value())
                .params(draftParams(draft))
                .param("delayAmount", amountOf(draft.delay()), Types.INTEGER)
                .param("delayUnit", unitOf(draft.delay()), Types.VARCHAR)
                .query(this::rule)
                .optional();
    }

    @Override
    public void delete(ItServiceId itService, RuleId id) {
        jdbc.sql("DELETE FROM automation_rules WHERE service_id = :itService AND id = :id")
                .param("itService", itService.value())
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
                        SELECT p.key AS service_key, r.number, run.outcome, run.detail, run.created_at
                          FROM automation_runs run
                          JOIN service_requests r ON r.id = run.request_id
                          JOIN services p ON p.id = r.service_id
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

    private static @Nullable Integer amountOf(@Nullable Delay delay) {
        return delay == null ? null : delay.amount();
    }

    private static @Nullable String unitOf(@Nullable Delay delay) {
        return delay == null ? null : delay.unit().name();
    }

    private static @Nullable Delay delayOf(ResultSet rs) throws SQLException {
        Integer amount = rs.getObject("delay_amount", Integer.class);
        String unit = rs.getString("delay_unit");
        return amount == null || unit == null ? null : Delay.of(Delay.Unit.valueOf(unit), amount);
    }

    private AutomationRule rule(ResultSet rs, int row) throws SQLException {
        ConditionsRow conditions = json.readValue(rs.getString("conditions"), ConditionsRow.class);
        return new AutomationRule(
                new RuleId(rs.getObject("id", UUID.class)),
                rs.getString("name"),
                rs.getBoolean("enabled"),
                Trigger.valueOf(rs.getString("fires_on")),
                delayOf(rs),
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
