package com.example.backend.configuration.contract.infrastructure;

import com.example.backend.configuration.contract.application.RequestTypeServices;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.platform.project.domain.RequestTypeId;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRequestTypeServices implements RequestTypeServices {

    private final JdbcClient jdbc;

    JdbcRequestTypeServices(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ItServiceId> serviceOf(RequestTypeId type) {
        return jdbc.sql("SELECT service_id FROM request_type_services WHERE request_type_id = :type")
                .param("type", type.value())
                .query((rs, rowNum) -> new ItServiceId(rs.getObject("service_id", UUID.class)))
                .optional();
    }

    @Override
    public void assign(RequestTypeId type, @Nullable ItServiceId service) {
        if (service == null) {
            jdbc.sql("DELETE FROM request_type_services WHERE request_type_id = :type")
                    .param("type", type.value())
                    .update();
            return;
        }
        jdbc.sql("""
                        INSERT INTO request_type_services (request_type_id, service_id) VALUES (:type, :service)
                        ON CONFLICT (request_type_id) DO UPDATE SET service_id = excluded.service_id
                        """)
                .param("type", type.value())
                .param("service", service.value())
                .update();
    }
}
