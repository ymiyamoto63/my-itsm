package com.example.backend.servicedesk.slagoal.infrastructure;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.servicedesk.request.application.PlanSlas;
import com.example.backend.servicedesk.request.domain.PlanSla;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.SlaGoal;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import com.example.backend.servicedesk.request.domain.SlaMetric;
import com.example.backend.servicedesk.slagoal.application.PlanSlaStore;
import com.example.backend.servicedesk.slagoal.domain.PlanSlaEntry;
import com.example.backend.servicedesk.slagoal.domain.PlanSlaSettings;
import com.example.backend.servicedesk.slametric.application.PlanMetricTargets;
import com.example.backend.servicedesk.slametric.domain.PlanMetricGoals;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcPlanSlaStore implements PlanSlaStore, PlanSlas, PlanMetricTargets {

    private static final String PLANS_OF_SUPPORT_DESK = """
            SELECT p.id FROM service_plans p
            JOIN services s ON s.id = p.service_id
            WHERE s.support_desk_id = :key
            """;

    private static final String PLANS_OF_REQUESTS = """
            SELECT r.plan_id FROM service_requests r
            WHERE r.id = ANY(:key) AND r.plan_id IS NOT NULL
            """;

    private record PlanRow(UUID plan, String planName, String serviceName, boolean aroundTheClock) {}

    private record GoalRow(UUID plan, SlaGoal goal) {}

    private record MetricGoalRow(UUID plan, String metric, Priority priority, Duration target) {}

    private record RequestPlan(UUID request, UUID plan, boolean aroundTheClock) {}

    private final JdbcClient jdbc;

    JdbcPlanSlaStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<PlanSlaEntry> findBySupportDesk(SupportDeskId supportDesk) {
        List<PlanRow> plans = jdbc.sql("""
                        SELECT p.id, p.name AS plan_name, s.name AS service_name,
                               coalesce(c.around_the_clock, false) AS around_the_clock
                        FROM service_plans p
                        JOIN services s ON s.id = p.service_id
                        LEFT JOIN plan_sla_calendars c ON c.plan_id = p.id
                        WHERE s.support_desk_id = :supportDesk
                        ORDER BY lower(s.name), p.position
                        """)
                .param("supportDesk", supportDesk.value())
                .query((rs, rowNum) -> new PlanRow(
                        rs.getObject("id", UUID.class),
                        rs.getString("plan_name"),
                        rs.getString("service_name"),
                        rs.getBoolean("around_the_clock")))
                .list();
        Map<UUID, SlaGoals> goals = goals(PLANS_OF_SUPPORT_DESK, supportDesk.value());
        Map<UUID, PlanMetricGoals> metricGoals = metricGoals(PLANS_OF_SUPPORT_DESK, supportDesk.value());
        return plans.stream()
                .map(plan -> new PlanSlaEntry(
                        new ServicePlanId(plan.plan()),
                        plan.planName(),
                        plan.serviceName(),
                        new PlanSlaSettings(
                                plan.aroundTheClock(),
                                goals.getOrDefault(plan.plan(), SlaGoals.NONE),
                                metricGoals.getOrDefault(plan.plan(), PlanMetricGoals.NONE))))
                .toList();
    }

    @Override
    public void save(ServicePlanId plan, PlanSlaSettings settings) {
        jdbc.sql("""
                        INSERT INTO plan_sla_calendars (plan_id, around_the_clock) VALUES (:plan, :aroundTheClock)
                        ON CONFLICT (plan_id) DO UPDATE SET around_the_clock = excluded.around_the_clock
                        """)
                .param("plan", plan.value())
                .param("aroundTheClock", settings.aroundTheClock())
                .update();
        jdbc.sql("DELETE FROM plan_sla_goals WHERE plan_id = :plan")
                .param("plan", plan.value())
                .update();
        for (SlaGoal goal : settings.goals().goals()) {
            jdbc.sql("""
                            INSERT INTO plan_sla_goals (plan_id, metric, priority, target_minutes)
                            VALUES (:plan, :metric, :priority, :minutes)
                            """)
                    .param("plan", plan.value())
                    .param("metric", goal.metric().name())
                    .param("priority", goal.priority().name())
                    .param("minutes", goal.target().toMinutes())
                    .update();
        }
        jdbc.sql("DELETE FROM plan_sla_metric_goals WHERE plan_id = :plan")
                .param("plan", plan.value())
                .update();
        settings.metricGoals()
                .goals()
                .forEach((metric, byPriority) -> byPriority.forEach((priority, target) -> jdbc.sql("""
                        INSERT INTO plan_sla_metric_goals (plan_id, metric_name, priority, target_minutes)
                        VALUES (:plan, :metric, :priority, :minutes)
                        """)
                        .param("plan", plan.value())
                        .param("metric", metric)
                        .param("priority", priority.name())
                        .param("minutes", target.toMinutes())
                        .update()));
    }

    @Override
    public Map<RequestId, PlanSla> findFor(Collection<RequestId> requests) {
        UUID[] ids = requests.stream().map(RequestId::value).toArray(UUID[]::new);
        List<RequestPlan> found = jdbc.sql("""
                        SELECT r.id, r.plan_id, coalesce(c.around_the_clock, false) AS around_the_clock
                        FROM service_requests r
                        LEFT JOIN plan_sla_calendars c ON c.plan_id = r.plan_id
                        WHERE r.id = ANY(:ids) AND r.plan_id IS NOT NULL
                        """)
                .param("ids", ids)
                .query((rs, rowNum) -> new RequestPlan(
                        rs.getObject("id", UUID.class),
                        rs.getObject("plan_id", UUID.class),
                        rs.getBoolean("around_the_clock")))
                .list();
        Map<UUID, SlaGoals> goals = goals(PLANS_OF_REQUESTS, ids);
        return found.stream()
                .collect(Collectors.toMap(
                        request -> new RequestId(request.request()),
                        request -> new PlanSla(
                                goals.getOrDefault(request.plan(), SlaGoals.NONE), request.aroundTheClock())));
    }

    @Override
    public Map<RequestId, PlanMetricGoals> metricGoalsFor(Collection<RequestId> requests) {
        UUID[] ids = requests.stream().map(RequestId::value).toArray(UUID[]::new);
        Map<UUID, PlanMetricGoals> goals = metricGoals(PLANS_OF_REQUESTS, ids);
        return jdbc
                .sql("SELECT id, plan_id FROM service_requests WHERE id = ANY(:ids) AND plan_id IS NOT NULL")
                .param("ids", ids)
                .query((rs, rowNum) ->
                        Map.entry(new RequestId(rs.getObject("id", UUID.class)), rs.getObject("plan_id", UUID.class)))
                .list()
                .stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey, entry -> goals.getOrDefault(entry.getValue(), PlanMetricGoals.NONE)));
    }

    private Map<UUID, SlaGoals> goals(String plans, Object key) {
        return jdbc
                .sql("SELECT plan_id, metric, priority, target_minutes FROM plan_sla_goals WHERE plan_id IN (" + plans
                        + ")")
                .param("key", key)
                .query((rs, rowNum) -> new GoalRow(
                        rs.getObject("plan_id", UUID.class),
                        new SlaGoal(
                                SlaMetric.valueOf(rs.getString("metric")),
                                Priority.valueOf(rs.getString("priority")),
                                Duration.ofMinutes(rs.getInt("target_minutes")))))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        GoalRow::plan,
                        Collectors.collectingAndThen(
                                Collectors.mapping(GoalRow::goal, Collectors.toList()), SlaGoals::new)));
    }

    private Map<UUID, PlanMetricGoals> metricGoals(String plans, Object key) {
        return jdbc
                .sql("SELECT plan_id, metric_name, priority, target_minutes FROM plan_sla_metric_goals"
                        + " WHERE plan_id IN (" + plans + ")")
                .param("key", key)
                .query((rs, rowNum) -> new MetricGoalRow(
                        rs.getObject("plan_id", UUID.class),
                        rs.getString("metric_name"),
                        Priority.valueOf(rs.getString("priority")),
                        Duration.ofMinutes(rs.getInt("target_minutes"))))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        MetricGoalRow::plan,
                        Collectors.collectingAndThen(
                                Collectors.groupingBy(
                                        MetricGoalRow::metric,
                                        Collectors.toMap(MetricGoalRow::priority, MetricGoalRow::target)),
                                PlanMetricGoals::new)));
    }
}
