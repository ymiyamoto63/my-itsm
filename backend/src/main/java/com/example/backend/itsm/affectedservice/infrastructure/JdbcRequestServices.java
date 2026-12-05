package com.example.backend.itsm.affectedservice.infrastructure;

import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.itsm.affectedservice.application.RequestServices;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRequestServices implements RequestServices {

    private static final String LINKS = """
            SELECT p.key, r.number, rs.service_id
            FROM request_services rs
            JOIN service_requests r ON r.id = rs.request_id
            JOIN support_desks p ON p.id = r.support_desk_id
            """;

    private final JdbcClient jdbc;

    JdbcRequestServices(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Set<ItServiceId> findServicesOf(RequestId request) {
        return jdbc
                .sql("SELECT service_id FROM request_services WHERE request_id = :request")
                .param("request", request.value())
                .query((rs, rowNum) -> new ItServiceId(rs.getObject("service_id", UUID.class)))
                .stream()
                .collect(Collectors.toSet());
    }

    @Override
    public void replace(RequestId request, Set<ItServiceId> services) {
        UUID[] ids = services.stream().map(ItServiceId::value).toArray(UUID[]::new);
        jdbc.sql("DELETE FROM request_services WHERE request_id = :request AND NOT service_id = ANY(:services)")
                .param("request", request.value())
                .param("services", ids)
                .update();
        jdbc.sql("""
                        INSERT INTO request_services (request_id, service_id)
                        SELECT :request, unnest(CAST(:services AS uuid[]))
                        ON CONFLICT DO NOTHING
                        """).param("request", request.value()).param("services", ids).update();
    }

    @Override
    public List<RequestKey> findRequestsAffecting(ItServiceId service) {
        return jdbc.sql(LINKS + " WHERE rs.service_id = :service")
                .param("service", service.value())
                .query(JdbcRequestServices::key)
                .list();
    }

    @Override
    public Map<RequestKey, Set<ItServiceId>> findAll() {
        Map<RequestKey, Set<ItServiceId>> links = new HashMap<>();
        jdbc.sql(LINKS).query((ResultSet rs) -> {
            links.computeIfAbsent(key(rs, 0), ignored -> new HashSet<>())
                    .add(new ItServiceId(rs.getObject("service_id", UUID.class)));
        });
        return links;
    }

    private static RequestKey key(ResultSet rs, int row) throws SQLException {
        return new RequestKey(new SupportDeskKey(rs.getString("key")), rs.getInt("number"));
    }
}
