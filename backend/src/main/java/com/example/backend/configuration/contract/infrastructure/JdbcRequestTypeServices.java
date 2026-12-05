package com.example.backend.configuration.contract.infrastructure;

import com.example.backend.configuration.contract.application.RequestTypeServices;
import com.example.backend.configuration.contract.domain.RequestTypeLink;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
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
    public Optional<RequestTypeLink> linkOf(RequestTypeId type) {
        return jdbc.sql("SELECT service_id, option_id FROM request_type_services WHERE request_type_id = :type")
                .param("type", type.value())
                .query((rs, rowNum) -> {
                    UUID option = rs.getObject("option_id", UUID.class);
                    return new RequestTypeLink(
                            new ItServiceId(rs.getObject("service_id", UUID.class)),
                            option == null ? null : new ServiceOptionId(option));
                })
                .optional();
    }

    @Override
    public void assign(RequestTypeId type, @Nullable RequestTypeLink link) {
        if (link == null) {
            jdbc.sql("DELETE FROM request_type_services WHERE request_type_id = :type")
                    .param("type", type.value())
                    .update();
            return;
        }
        ServiceOptionId option = link.option();
        jdbc.sql("""
                        INSERT INTO request_type_services (request_type_id, service_id, option_id)
                        VALUES (:type, :service, :option)
                        ON CONFLICT (request_type_id)
                        DO UPDATE SET service_id = excluded.service_id, option_id = excluded.option_id
                        """)
                .param("type", type.value())
                .param("service", link.service().value())
                .param("option", option == null ? null : option.value())
                .update();
    }
}
