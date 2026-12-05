package com.example.backend.configuration.servicecatalog.infrastructure;

import com.example.backend.configuration.servicecatalog.application.ServiceOptions;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceOption;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionDraft;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import com.example.backend.shared.domain.ConflictException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcServiceOptions implements ServiceOptions {

    private static final String SELECT = "SELECT id, service_id, name, description FROM service_options";

    private final JdbcClient jdbc;

    JdbcServiceOptions(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ServiceOption> findByService(ItServiceId service) {
        return jdbc.sql(SELECT + " WHERE service_id = :service ORDER BY lower(name)")
                .param("service", service.value())
                .query(JdbcServiceOptions::map)
                .list();
    }

    @Override
    public Optional<ServiceOption> find(ServiceOptionId id) {
        return jdbc.sql(SELECT + " WHERE id = :id")
                .param("id", id.value())
                .query(JdbcServiceOptions::map)
                .optional();
    }

    @Override
    public void insert(ItServiceId service, ServiceOptionDraft draft) {
        try {
            jdbc.sql("""
                            INSERT INTO service_options (service_id, name, description)
                            VALUES (:service, :name, :description)
                            """)
                    .param("service", service.value())
                    .param("name", draft.name())
                    .param("description", draft.description())
                    .update();
        } catch (DuplicateKeyException e) {
            throw nameTaken(draft);
        }
    }

    @Override
    public void update(ServiceOptionId id, ServiceOptionDraft draft) {
        try {
            jdbc.sql("UPDATE service_options SET name = :name, description = :description WHERE id = :id")
                    .param("id", id.value())
                    .param("name", draft.name())
                    .param("description", draft.description())
                    .update();
        } catch (DuplicateKeyException e) {
            throw nameTaken(draft);
        }
    }

    @Override
    public void delete(ServiceOptionId id) {
        try {
            jdbc.sql("DELETE FROM service_options WHERE id = :id")
                    .param("id", id.value())
                    .update();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("option " + id.value() + " is still in use");
        }
    }

    private static ConflictException nameTaken(ServiceOptionDraft draft) {
        return new ConflictException("an option of the service is already named " + draft.name());
    }

    private static ServiceOption map(ResultSet rs, int row) throws SQLException {
        return new ServiceOption(
                new ServiceOptionId(rs.getObject("id", UUID.class)),
                new ItServiceId(rs.getObject("service_id", UUID.class)),
                new ServiceOptionDraft(rs.getString("name"), rs.getString("description")));
    }
}
