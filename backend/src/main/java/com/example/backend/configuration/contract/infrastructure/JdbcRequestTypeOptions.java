package com.example.backend.configuration.contract.infrastructure;

import com.example.backend.configuration.contract.application.RequestTypeOptions;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRequestTypeOptions implements RequestTypeOptions {

    private final JdbcClient jdbc;

    JdbcRequestTypeOptions(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ServiceOptionId> optionOf(RequestTypeId type) {
        return jdbc.sql("SELECT option_id FROM request_type_options WHERE request_type_id = :type")
                .param("type", type.value())
                .query((rs, rowNum) -> new ServiceOptionId(rs.getObject("option_id", UUID.class)))
                .optional();
    }

    @Override
    public void assign(RequestTypeId type, @Nullable ServiceOptionId option) {
        if (option == null) {
            jdbc.sql("DELETE FROM request_type_options WHERE request_type_id = :type")
                    .param("type", type.value())
                    .update();
            return;
        }
        jdbc.sql("""
                        INSERT INTO request_type_options (request_type_id, option_id)
                        VALUES (:type, :option)
                        ON CONFLICT (request_type_id) DO UPDATE SET option_id = excluded.option_id
                        """)
                .param("type", type.value())
                .param("option", option.value())
                .update();
    }
}
