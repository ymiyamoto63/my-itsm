package com.example.backend.servicedesk.request.infrastructure;

import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.servicedesk.request.application.SupportDeskSlaGoals;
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
class JdbcSupportDeskSlaGoals implements SupportDeskSlaGoals {

    private final JdbcClient jdbc;

    JdbcSupportDeskSlaGoals(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public SlaGoals find(SupportDeskId supportDesk) {
        return new SlaGoals(jdbc.sql("""
                        SELECT metric, priority, target_minutes
                        FROM support_desk_sla_goals
                        WHERE support_desk_id = :supportDesk
                        """)
                .param("supportDesk", supportDesk.value())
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
    public Map<RequestTypeId, SlaGoals> findTypeGoals(SupportDeskId supportDesk) {
        return jdbc
                .sql("""
                        SELECT g.request_type_id, g.metric, g.priority, g.target_minutes
                        FROM request_type_sla_goals g
                        JOIN request_types t ON t.id = g.request_type_id
                        WHERE t.support_desk_id = :supportDesk
                        """)
                .param("supportDesk", supportDesk.value())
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
    public void save(SupportDeskId supportDesk, SlaGoals goals) {
        jdbc.sql("DELETE FROM support_desk_sla_goals WHERE support_desk_id = :supportDesk")
                .param("supportDesk", supportDesk.value())
                .update();
        for (SlaGoal goal : goals.goals()) {
            jdbc.sql("""
                            INSERT INTO support_desk_sla_goals (support_desk_id, metric, priority, target_minutes)
                            VALUES (:supportDesk, :metric, :priority, :minutes)
                            """)
                    .param("supportDesk", supportDesk.value())
                    .param("metric", goal.metric().name())
                    .param("priority", goal.priority().name())
                    .param("minutes", goal.target().toMinutes())
                    .update();
        }
    }
}
