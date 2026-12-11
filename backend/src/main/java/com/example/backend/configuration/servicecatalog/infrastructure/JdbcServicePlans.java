package com.example.backend.configuration.servicecatalog.infrastructure;

import com.example.backend.configuration.servicecatalog.application.ServicePlans;
import com.example.backend.configuration.servicecatalog.domain.AvailabilityTarget;
import com.example.backend.configuration.servicecatalog.domain.CatalogPlan;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import com.example.backend.configuration.servicecatalog.domain.ServicePlan;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanDraft;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.shared.domain.ConflictException;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcServicePlans implements ServicePlans {

    private static final String SELECT = """
            SELECT p.id, p.service_id, p.name, p.description, p.availability_target,
                   array(SELECT o.option_id FROM service_plan_options o WHERE o.plan_id = p.id) AS options
            FROM service_plans p
            """;

    private final JdbcClient jdbc;

    JdbcServicePlans(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ServicePlan> findByService(ItServiceId service) {
        return jdbc.sql(SELECT + " WHERE p.service_id = :service ORDER BY p.position")
                .param("service", service.value())
                .query(JdbcServicePlans::map)
                .list();
    }

    @Override
    public List<CatalogPlan> findAll() {
        return jdbc.sql("""
                        SELECT p.id, p.name, s.name AS service_name
                        FROM service_plans p
                        JOIN services s ON s.id = p.service_id
                        ORDER BY lower(s.name), p.position
                        """)
                .query((rs, rowNum) -> new CatalogPlan(
                        new ServicePlanId(rs.getObject("id", UUID.class)),
                        rs.getString("name"),
                        rs.getString("service_name")))
                .list();
    }

    @Override
    public Optional<ServicePlan> find(ServicePlanId id) {
        return jdbc.sql(SELECT + " WHERE p.id = :id")
                .param("id", id.value())
                .query(JdbcServicePlans::map)
                .optional();
    }

    @Override
    public void insert(ItServiceId service, ServicePlanDraft draft) {
        try {
            UUID id = jdbc.sql("""
                            INSERT INTO service_plans (service_id, name, description, availability_target, position)
                            VALUES (:service, :name, :description, :availabilityTarget,
                                    (SELECT coalesce(max(position) + 1, 0) FROM service_plans WHERE service_id = :service))
                            RETURNING id
                            """)
                    .param("service", service.value())
                    .param("name", draft.name())
                    .param("description", draft.description())
                    .param("availabilityTarget", availabilityTarget(draft))
                    .query(UUID.class)
                    .single();
            includeOptions(new ServicePlanId(id), draft);
        } catch (DuplicateKeyException e) {
            throw nameTaken(draft);
        }
    }

    @Override
    public void update(ServicePlanId id, ServicePlanDraft draft) {
        try {
            jdbc.sql("""
                            UPDATE service_plans
                            SET name = :name, description = :description, availability_target = :availabilityTarget
                            WHERE id = :id
                            """)
                    .param("id", id.value())
                    .param("name", draft.name())
                    .param("description", draft.description())
                    .param("availabilityTarget", availabilityTarget(draft))
                    .update();
        } catch (DuplicateKeyException e) {
            throw nameTaken(draft);
        }
        jdbc.sql("DELETE FROM service_plan_options WHERE plan_id = :id")
                .param("id", id.value())
                .update();
        includeOptions(id, draft);
    }

    @Override
    public void delete(ServicePlanId id) {
        try {
            jdbc.sql("DELETE FROM service_plans WHERE id = :id")
                    .param("id", id.value())
                    .update();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("plan " + id.value() + " is still chosen by a contract or a request");
        }
    }

    @Override
    public void reorder(List<ServicePlanId> lowestFirst) {
        IntStream.range(0, lowestFirst.size())
                .forEach(position -> jdbc.sql("UPDATE service_plans SET position = :position WHERE id = :id")
                        .param("position", position)
                        .param("id", lowestFirst.get(position).value())
                        .update());
    }

    private void includeOptions(ServicePlanId plan, ServicePlanDraft draft) {
        draft.options()
                .forEach(option -> jdbc.sql(
                                "INSERT INTO service_plan_options (plan_id, option_id) VALUES (:plan, :option)")
                        .param("plan", plan.value())
                        .param("option", option.value())
                        .update());
    }

    private static ConflictException nameTaken(ServicePlanDraft draft) {
        return new ConflictException("a plan of the service is already named " + draft.name());
    }

    private static @Nullable BigDecimal availabilityTarget(ServicePlanDraft draft) {
        AvailabilityTarget target = draft.availabilityTarget();
        return target == null ? null : target.percent();
    }

    private static ServicePlan map(ResultSet rs, int row) throws SQLException {
        UUID[] options = (UUID[]) rs.getArray("options").getArray();
        return new ServicePlan(
                new ServicePlanId(rs.getObject("id", UUID.class)),
                new ItServiceId(rs.getObject("service_id", UUID.class)),
                new ServicePlanDraft(
                        rs.getString("name"),
                        rs.getString("description"),
                        Arrays.stream(options).map(ServiceOptionId::new).collect(Collectors.toSet()),
                        availabilityTargetOf(rs)));
    }

    private static @Nullable AvailabilityTarget availabilityTargetOf(ResultSet rs) throws SQLException {
        BigDecimal percent = rs.getBigDecimal("availability_target");
        return percent == null ? null : new AvailabilityTarget(percent);
    }
}
