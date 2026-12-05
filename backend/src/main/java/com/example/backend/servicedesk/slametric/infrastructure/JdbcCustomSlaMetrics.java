package com.example.backend.servicedesk.slametric.infrastructure;

import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.slametric.application.CustomSlaMetrics;
import com.example.backend.servicedesk.slametric.domain.CustomSlaMetric;
import com.example.backend.servicedesk.slametric.domain.SlaStart;
import com.example.backend.servicedesk.slametric.domain.SlaStop;
import java.sql.Array;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcCustomSlaMetrics implements CustomSlaMetrics {

    private final JdbcClient jdbc;

    JdbcCustomSlaMetrics(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private record Row(UUID id, String name, SlaStart startsOn, SlaStop stopsOn, Set<StatusCategory> pausedIn) {}

    private record GoalRow(UUID metric, Priority priority, Duration target) {}

    @Override
    public List<CustomSlaMetric> findBySupportDesk(SupportDeskId supportDesk) {
        List<Row> rows = jdbc.sql("""
                        SELECT id, name, starts_on, stops_on, paused_in
                        FROM sla_metrics
                        WHERE support_desk_id = :supportDesk
                        ORDER BY position
                        """)
                .param("supportDesk", supportDesk.value())
                .query((rs, rowNum) -> new Row(
                        rs.getObject("id", UUID.class),
                        rs.getString("name"),
                        SlaStart.valueOf(rs.getString("starts_on")),
                        SlaStop.valueOf(rs.getString("stops_on")),
                        statuses(rs.getArray("paused_in"))))
                .list();
        Map<UUID, Map<Priority, Duration>> goals = jdbc
                .sql("""
                        SELECT g.metric_id, g.priority, g.target_minutes
                        FROM sla_metric_goals g
                        JOIN sla_metrics m ON m.id = g.metric_id
                        WHERE m.support_desk_id = :supportDesk
                        """)
                .param("supportDesk", supportDesk.value())
                .query((rs, rowNum) -> new GoalRow(
                        rs.getObject("metric_id", UUID.class),
                        Priority.valueOf(rs.getString("priority")),
                        Duration.ofMinutes(rs.getInt("target_minutes"))))
                .list()
                .stream()
                .collect(Collectors.groupingBy(GoalRow::metric, Collectors.toMap(GoalRow::priority, GoalRow::target)));
        return rows.stream()
                .map(row -> new CustomSlaMetric(
                        row.name(),
                        row.startsOn(),
                        row.stopsOn(),
                        row.pausedIn(),
                        goals.getOrDefault(row.id(), Map.of())))
                .toList();
    }

    @Override
    public void replace(SupportDeskId supportDesk, List<CustomSlaMetric> metrics) {
        jdbc.sql("DELETE FROM sla_metrics WHERE support_desk_id = :supportDesk")
                .param("supportDesk", supportDesk.value())
                .update();
        for (int position = 0; position < metrics.size(); position++) {
            CustomSlaMetric metric = metrics.get(position);
            UUID id = jdbc.sql("""
                            INSERT INTO sla_metrics (support_desk_id, name, starts_on, stops_on, paused_in, position)
                            VALUES (:supportDesk, :name, :startsOn, :stopsOn, :pausedIn, :position)
                            RETURNING id
                            """)
                    .param("supportDesk", supportDesk.value())
                    .param("name", metric.name())
                    .param("startsOn", metric.startsOn().name())
                    .param("stopsOn", metric.stopsOn().name())
                    .param(
                            "pausedIn",
                            metric.pausedIn().stream().map(Enum::name).sorted().toArray(String[]::new))
                    .param("position", position)
                    .query(UUID.class)
                    .single();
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

    private static Set<StatusCategory> statuses(Array array) throws SQLException {
        return Arrays.stream((String[]) array.getArray())
                .map(StatusCategory::valueOf)
                .collect(Collectors.toSet());
    }
}
