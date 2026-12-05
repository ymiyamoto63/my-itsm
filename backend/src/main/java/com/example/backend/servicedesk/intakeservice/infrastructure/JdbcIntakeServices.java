package com.example.backend.servicedesk.intakeservice.infrastructure;

import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.servicedesk.intakeservice.application.IntakeServices;
import com.example.backend.servicedesk.intakeservice.domain.RecordedIntake;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.sql.Types;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcIntakeServices implements IntakeServices {

    private final JdbcClient jdbc;

    JdbcIntakeServices(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void record(RequestId request, ItServiceId service, @Nullable ContractId contract) {
        jdbc.sql("""
                        INSERT INTO request_intake_services (request_id, service_id, contract_id)
                        VALUES (:request, :service, :contract)
                        """)
                .param("request", request.value())
                .param("service", service.value())
                .param("contract", contract == null ? null : contract.value(), Types.OTHER)
                .update();
        if (contract != null) {
            jdbc.sql("""
                            UPDATE service_requests
                            SET plan_id = (SELECT plan_id FROM contracts WHERE id = :contract)
                            WHERE id = :request
                            """)
                    .param("request", request.value())
                    .param("contract", contract.value())
                    .update();
        }
    }

    @Override
    public Optional<RecordedIntake> find(RequestId request) {
        return jdbc.sql("""
                        SELECT i.service_id, i.contract_id, p.name AS plan_name
                        FROM request_intake_services i
                        JOIN service_requests r ON r.id = i.request_id
                        LEFT JOIN service_plans p ON p.id = r.plan_id
                        WHERE i.request_id = :request
                        """)
                .param("request", request.value())
                .query((rs, rowNum) -> {
                    UUID contract = rs.getObject("contract_id", UUID.class);
                    return new RecordedIntake(
                            new ItServiceId(rs.getObject("service_id", UUID.class)),
                            contract == null ? null : new ContractId(contract),
                            rs.getString("plan_name"));
                })
                .optional();
    }
}
