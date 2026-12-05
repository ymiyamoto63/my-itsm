package com.example.backend.servicedesk.sla.infrastructure;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.sla.application.SlaMetrics;
import com.example.backend.servicedesk.sla.domain.MetricGoals;
import com.example.backend.servicedesk.sla.domain.SlaMetric;
import com.example.backend.servicedesk.sla.domain.SlaMetricId;
import com.example.backend.servicedesk.sla.domain.SlaStart;
import com.example.backend.servicedesk.sla.domain.SlaStop;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcSlaMetrics implements SlaMetrics {

    private final JdbcClient jdbc;

    JdbcSlaMetrics(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private record Row(UUID id, String name, SlaStart startsOn, SlaStop stopsOn, Set<StatusCategory> pausedIn) {}

    record GoalRow(UUID owner, UUID metric, Priority priority, Duration target) {

        static GoalRow of(ResultSet rs, String owner) throws SQLException {
            return new GoalRow(
                    rs.getObject(owner, UUID.class),
                    rs.getObject("metric_id", UUID.class),
                    Priority.valueOf(rs.getString("priority")),
                    Duration.ofMinutes(rs.getInt("target_minutes")));
        }

        static Map<UUID, MetricGoals> byOwner(List<GoalRow> rows) {
            return rows.stream()
                    .collect(Collectors.groupingBy(
                            GoalRow::owner,
                            Collectors.collectingAndThen(
                                    Collectors.groupingBy(
                                            row -> new SlaMetricId(row.metric()),
                                            Collectors.toMap(GoalRow::priority, GoalRow::target)),
                                    MetricGoals::new)));
        }
    }

    @Override
    public List<SlaMetric> findByItService(ItServiceId itService) {
        List<Row> rows = jdbc.sql("""
                        SELECT id, name, starts_on, stops_on, paused_in
                        FROM sla_metrics
                        WHERE service_id = :itService
                        ORDER BY position
                        """)
                .param("itService", itService.value())
                .query((rs, rowNum) -> new Row(
                        rs.getObject("id", UUID.class),
                        rs.getString("name"),
                        SlaStart.valueOf(rs.getString("starts_on")),
                        SlaStop.valueOf(rs.getString("stops_on")),
                        statuses(rs.getArray("paused_in"))))
                .list();
        Map<UUID, MetricGoals> goals = GoalRow.byOwner(jdbc.sql("""
                        SELECT m.service_id, g.metric_id, g.priority, g.target_minutes
                        FROM sla_metric_goals g
                        JOIN sla_metrics m ON m.id = g.metric_id
                        WHERE m.service_id = :itService
                        """)
                .param("itService", itService.value())
                .query((rs, rowNum) -> GoalRow.of(rs, "service_id"))
                .list());
        MetricGoals ofService = goals.getOrDefault(itService.value(), MetricGoals.NONE);
        return rows.stream()
                .map(row -> new SlaMetric(
                        new SlaMetricId(row.id()),
                        row.name(),
                        row.startsOn(),
                        row.stopsOn(),
                        row.pausedIn(),
                        ofService.goals().getOrDefault(new SlaMetricId(row.id()), Map.of())))
                .toList();
    }

    @Override
    public void save(ItServiceId itService, List<SlaMetric> metrics) {
        UUID[] kept = metrics.stream()
                .map(SlaMetric::id)
                .filter(Objects::nonNull)
                .map(SlaMetricId::value)
                .toArray(UUID[]::new);
        jdbc.sql("DELETE FROM sla_metrics WHERE service_id = :itService AND NOT (id = ANY(:kept))")
                .param("itService", itService.value())
                .param("kept", kept)
                .update();
        jdbc.sql("UPDATE sla_metrics SET name = id::text, position = position + 1000 WHERE service_id = :itService")
                .param("itService", itService.value())
                .update();
        for (int position = 0; position < metrics.size(); position++) {
            SlaMetric metric = metrics.get(position);
            UUID id = jdbc.sql("""
                            INSERT INTO sla_metrics (id, service_id, name, starts_on, stops_on, paused_in, position)
                            VALUES (coalesce(:id, uuidv7()), :itService, :name, :startsOn, :stopsOn, :pausedIn, :position)
                            ON CONFLICT (id) DO UPDATE SET
                                name = excluded.name,
                                starts_on = excluded.starts_on,
                                stops_on = excluded.stops_on,
                                paused_in = excluded.paused_in,
                                position = excluded.position
                            RETURNING id
                            """)
                    .param("id", metric.id() == null ? null : metric.id().value(), Types.OTHER)
                    .param("itService", itService.value())
                    .param("name", metric.name())
                    .param("startsOn", metric.startsOn().name())
                    .param("stopsOn", metric.stopsOn().name())
                    .param(
                            "pausedIn",
                            metric.pausedIn().stream().map(Enum::name).sorted().toArray(String[]::new))
                    .param("position", position)
                    .query(UUID.class)
                    .single();
            jdbc.sql("DELETE FROM sla_metric_goals WHERE metric_id = :metric")
                    .param("metric", id)
                    .update();
            for (Map.Entry<Priority, Duration> goal : metric.goals().entrySet()) {
                jdbc.sql("""
                                INSERT INTO sla_metric_goals (metric_id, priority, target_minutes)
                                VALUES (:metric, :priority, :minutes)
                                """)
                        .param("metric", id)
                        .param("priority", goal.getKey().name())
                        .param("minutes", goal.getValue().toMinutes())
                        .update();
            }
        }
    }

    @Override
    public MetricGoals findTypeGoals(RequestTypeId type) {
        return GoalRow.byOwner(jdbc.sql("""
                                SELECT request_type_id, metric_id, priority, target_minutes
                                FROM request_type_sla_goals
                                WHERE request_type_id = :type
                                """)
                        .param("type", type.value())
                        .query((rs, rowNum) -> GoalRow.of(rs, "request_type_id"))
                        .list())
                .getOrDefault(type.value(), MetricGoals.NONE);
    }

    @Override
    public Map<RequestTypeId, MetricGoals> findTypeGoalsOf(ItServiceId itService) {
        return GoalRow.byOwner(jdbc.sql("""
                                SELECT g.request_type_id, g.metric_id, g.priority, g.target_minutes
                                FROM request_type_sla_goals g
                                JOIN request_types t ON t.id = g.request_type_id
                                WHERE t.service_id = :itService
                                """)
                        .param("itService", itService.value())
                        .query((rs, rowNum) -> GoalRow.of(rs, "request_type_id"))
                        .list())
                .entrySet()
                .stream()
                .collect(Collectors.toMap(entry -> new RequestTypeId(entry.getKey()), Map.Entry::getValue));
    }

    @Override
    public void saveTypeGoals(RequestTypeId type, MetricGoals goals) {
        jdbc.sql("DELETE FROM request_type_sla_goals WHERE request_type_id = :type")
                .param("type", type.value())
                .update();
        goals.goals()
                .forEach((metric, byPriority) -> byPriority.forEach((priority, target) -> jdbc.sql("""
                        INSERT INTO request_type_sla_goals (request_type_id, metric_id, priority, target_minutes)
                        VALUES (:type, :metric, :priority, :minutes)
                        """)
                        .param("type", type.value())
                        .param("metric", metric.value())
                        .param("priority", priority.name())
                        .param("minutes", target.toMinutes())
                        .update()));
    }

    private static Set<StatusCategory> statuses(Array array) throws SQLException {
        return Arrays.stream((String[]) array.getArray())
                .map(StatusCategory::valueOf)
                .collect(Collectors.toSet());
    }
}
