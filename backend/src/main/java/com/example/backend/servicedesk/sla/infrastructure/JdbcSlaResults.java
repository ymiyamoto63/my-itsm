package com.example.backend.servicedesk.sla.infrastructure;

import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.sla.application.SlaResults;
import com.example.backend.servicedesk.sla.domain.MetricClock;
import com.example.backend.servicedesk.sla.domain.SlaMetricId;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcSlaResults implements SlaResults {

    private record Row(UUID request, MetricClock result) {}

    private final JdbcClient jdbc;

    JdbcSlaResults(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<RequestId, List<MetricClock>> findFor(Collection<RequestId> requests) {
        return jdbc
                .sql("""
                        SELECT request_id, metric_id, metric_name, goal_minutes, elapsed_microseconds
                        FROM request_sla_results
                        WHERE request_id = ANY(:requests)
                        ORDER BY request_id, metric_name
                        """)
                .param("requests", requests.stream().map(RequestId::value).toArray(UUID[]::new))
                .query((rs, rowNum) -> new Row(
                        rs.getObject("request_id", UUID.class),
                        new MetricClock(
                                new SlaMetricId(rs.getObject("metric_id", UUID.class)),
                                new SlaClock(
                                        rs.getString("metric_name"),
                                        SlaClock.Phase.STOPPED,
                                        Duration.ofMinutes(rs.getInt("goal_minutes")),
                                        Duration.of(rs.getLong("elapsed_microseconds"), ChronoUnit.MICROS)))))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        row -> new RequestId(row.request()), Collectors.mapping(Row::result, Collectors.toList())));
    }

    @Override
    public void keep(RequestId request, List<MetricClock> stopped) {
        for (MetricClock result : stopped) {
            jdbc.sql("""
                            INSERT INTO request_sla_results
                                (request_id, metric_id, metric_name, goal_minutes, elapsed_microseconds)
                            VALUES (:request, :metric, :name, :goal, :elapsed)
                            ON CONFLICT (request_id, metric_id) DO NOTHING
                            """)
                    .param("request", request.value())
                    .param("metric", result.metric().value())
                    .param("name", result.clock().metric())
                    .param("goal", result.clock().goal().toMinutes())
                    .param("elapsed", result.clock().elapsed().toNanos() / 1000)
                    .update();
        }
    }

    @Override
    public void forget(RequestId request, Set<SlaMetricId> metrics) {
        jdbc.sql("DELETE FROM request_sla_results WHERE request_id = :request AND metric_id = ANY(:metrics)")
                .param("request", request.value())
                .param("metrics", metrics.stream().map(SlaMetricId::value).toArray(UUID[]::new))
                .update();
    }

    @Override
    public void forgetAll(RequestId request) {
        jdbc.sql("DELETE FROM request_sla_results WHERE request_id = :request")
                .param("request", request.value())
                .update();
    }
}
