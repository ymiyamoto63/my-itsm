package com.example.backend.servicedesk.sla.infrastructure;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.sla.application.PlanSlaStore;
import com.example.backend.servicedesk.sla.domain.MetricGoals;
import com.example.backend.servicedesk.sla.domain.PlanSla;
import com.example.backend.servicedesk.sla.domain.PlanSlaEntry;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcPlanSlaStore implements PlanSlaStore {

    private static final String PLANS_OF_SERVICE = """
            SELECT p.id FROM service_plans p WHERE p.service_id = :key
            """;

    private static final String PLANS_OF_REQUESTS = """
            SELECT r.plan_id FROM service_requests r
            WHERE r.id = ANY(:key) AND r.plan_id IS NOT NULL
            """;

    private record PlanRow(UUID plan, String planName, String serviceName, boolean aroundTheClock) {}

    private record RequestPlan(UUID request, UUID plan, boolean aroundTheClock) {}

    private final JdbcClient jdbc;

    JdbcPlanSlaStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<PlanSlaEntry> findByItService(ItServiceId itService) {
        List<PlanRow> plans = jdbc.sql("""
                        SELECT p.id, p.name AS plan_name, s.name AS service_name,
                               coalesce(c.around_the_clock, false) AS around_the_clock
                        FROM service_plans p
                        JOIN services s ON s.id = p.service_id
                        LEFT JOIN plan_sla_calendars c ON c.plan_id = p.id
                        WHERE s.id = :itService
                        ORDER BY lower(s.name), p.position
                        """)
                .param("itService", itService.value())
                .query((rs, rowNum) -> new PlanRow(
                        rs.getObject("id", UUID.class),
                        rs.getString("plan_name"),
                        rs.getString("service_name"),
                        rs.getBoolean("around_the_clock")))
                .list();
        Map<UUID, MetricGoals> goals = goals(PLANS_OF_SERVICE, itService.value());
        return plans.stream()
                .map(plan -> new PlanSlaEntry(
                        new ServicePlanId(plan.plan()),
                        plan.planName(),
                        plan.serviceName(),
                        new PlanSla(plan.aroundTheClock(), goals.getOrDefault(plan.plan(), MetricGoals.NONE))))
                .toList();
    }

    @Override
    public void save(ServicePlanId plan, PlanSla settings) {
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
        settings.goals()
                .goals()
                .forEach((metric, byPriority) -> byPriority.forEach((priority, target) -> jdbc.sql("""
                        INSERT INTO plan_sla_goals (plan_id, metric_id, priority, target_minutes)
                        VALUES (:plan, :metric, :priority, :minutes)
                        """)
                        .param("plan", plan.value())
                        .param("metric", metric.value())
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
        Map<UUID, MetricGoals> goals = goals(PLANS_OF_REQUESTS, ids);
        return found.stream()
                .collect(Collectors.toMap(
                        request -> new RequestId(request.request()),
                        request -> new PlanSla(
                                request.aroundTheClock(), goals.getOrDefault(request.plan(), MetricGoals.NONE))));
    }

    private Map<UUID, MetricGoals> goals(String plans, Object key) {
        return JdbcSlaMetrics.GoalRow.byOwner(
                jdbc.sql("SELECT plan_id, metric_id, priority, target_minutes FROM plan_sla_goals WHERE plan_id IN ("
                                + plans + ")")
                        .param("key", key)
                        .query((rs, rowNum) -> JdbcSlaMetrics.GoalRow.of(rs, "plan_id"))
                        .list());
    }
}
