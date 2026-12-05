package com.example.backend.servicedesk.request.infrastructure;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.application.ItServiceSlaGoals;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.SlaGoal;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import com.example.backend.servicedesk.request.domain.SlaMetric;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcItServiceSlaGoals implements ItServiceSlaGoals {

    private final JdbcClient jdbc;

    JdbcItServiceSlaGoals(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public SlaGoals find(ItServiceId itService) {
        return new SlaGoals(jdbc.sql("""
                        SELECT metric, priority, target_minutes
                        FROM service_sla_goals
                        WHERE service_id = :itService
                        """)
                .param("itService", itService.value())
                .query((rs, rowNum) -> goal(rs))
                .list());
    }

    @Override
    public SlaGoals findForType(RequestTypeId type) {
        return new SlaGoals(jdbc.sql("""
                        SELECT metric, priority, target_minutes
                        FROM request_type_sla_goals
                        WHERE request_type_id = :type
                        """)
                .param("type", type.value())
                .query((rs, rowNum) -> goal(rs))
                .list());
    }

    private record TypeGoal(RequestTypeId type, SlaGoal goal) {}

    @Override
    public Map<RequestTypeId, SlaGoals> findTypeGoals(ItServiceId itService) {
        return jdbc
                .sql("""
                        SELECT g.request_type_id, g.metric, g.priority, g.target_minutes
                        FROM request_type_sla_goals g
                        JOIN request_types t ON t.id = g.request_type_id
                        WHERE t.service_id = :itService
                        """)
                .param("itService", itService.value())
                .query((rs, rowNum) ->
                        new TypeGoal(new RequestTypeId(rs.getObject("request_type_id", UUID.class)), goal(rs)))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        TypeGoal::type,
                        Collectors.collectingAndThen(
                                Collectors.mapping(TypeGoal::goal, Collectors.toList()), SlaGoals::new)));
    }

    @Override
    public void saveForType(RequestTypeId type, SlaGoals goals) {
        jdbc.sql("DELETE FROM request_type_sla_goals WHERE request_type_id = :type")
                .param("type", type.value())
                .update();
        for (SlaGoal goal : goals.goals()) {
            jdbc.sql("""
                            INSERT INTO request_type_sla_goals (request_type_id, metric, priority, target_minutes)
                            VALUES (:type, :metric, :priority, :minutes)
                            """)
                    .param("type", type.value())
                    .param("metric", goal.metric().name())
                    .param("priority", goal.priority().name())
                    .param("minutes", goal.target().toMinutes())
                    .update();
        }
    }

    private static SlaGoal goal(ResultSet rs) throws SQLException {
        return new SlaGoal(
                SlaMetric.valueOf(rs.getString("metric")),
                Priority.valueOf(rs.getString("priority")),
                Duration.ofMinutes(rs.getInt("target_minutes")));
    }

    @Override
    public void save(ItServiceId itService, SlaGoals goals) {
        jdbc.sql("DELETE FROM service_sla_goals WHERE service_id = :itService")
                .param("itService", itService.value())
                .update();
        for (SlaGoal goal : goals.goals()) {
            jdbc.sql("""
                            INSERT INTO service_sla_goals (service_id, metric, priority, target_minutes)
                            VALUES (:itService, :metric, :priority, :minutes)
                            """)
                    .param("itService", itService.value())
                    .param("metric", goal.metric().name())
                    .param("priority", goal.priority().name())
                    .param("minutes", goal.target().toMinutes())
                    .update();
        }
    }
}
