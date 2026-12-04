package com.example.backend.servicedesk.intakeservice.infrastructure;

import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.servicedesk.intakeservice.application.IntakeServices;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.util.Optional;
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
    public void record(RequestId request, RequestTypeId type) {
        jdbc.sql("""
                        INSERT INTO request_intake_services (request_id, service_id)
                        SELECT :request, service_id FROM request_type_services WHERE request_type_id = :type
                        """)
                .param("request", request.value())
                .param("type", type.value())
                .update();
    }

    @Override
    public Optional<ItServiceId> find(RequestId request) {
        return jdbc.sql("SELECT service_id FROM request_intake_services WHERE request_id = :request")
                .param("request", request.value())
                .query((rs, rowNum) -> new ItServiceId(rs.getObject("service_id", UUID.class)))
                .optional();
    }
}
