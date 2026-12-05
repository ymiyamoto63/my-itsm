package com.example.backend.servicedesk.intakeservice.infrastructure;

import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.servicedesk.intakeservice.application.IntakeServices;
import com.example.backend.servicedesk.intakeservice.domain.RecordedIntake;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcIntakeServices implements IntakeServices {

    private final JdbcClient jdbc;

    JdbcIntakeServices(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void record(RequestId request, ContractId contract) {
        jdbc.sql("""
                        UPDATE service_requests
                        SET contract_id = :contract, plan_id = (SELECT plan_id FROM contracts WHERE id = :contract)
                        WHERE id = :request
                        """)
                .param("request", request.value())
                .param("contract", contract.value())
                .update();
    }

    @Override
    public RecordedIntake find(RequestId request) {
        return jdbc.sql("""
                        SELECT r.contract_id, p.name AS plan_name
                        FROM service_requests r
                        LEFT JOIN service_plans p ON p.id = r.plan_id
                        WHERE r.id = :request
                        """)
                .param("request", request.value())
                .query((rs, rowNum) -> {
                    UUID contract = rs.getObject("contract_id", UUID.class);
                    return new RecordedIntake(
                            contract == null ? null : new ContractId(contract), rs.getString("plan_name"));
                })
                .single();
    }
}
