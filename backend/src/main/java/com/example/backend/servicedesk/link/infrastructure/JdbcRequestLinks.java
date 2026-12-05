package com.example.backend.servicedesk.link.infrastructure;

import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.link.application.RequestLinks;
import com.example.backend.servicedesk.link.domain.LinkKind;
import com.example.backend.servicedesk.link.domain.RequestLink;
import com.example.backend.servicedesk.link.domain.RequestLinkId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRequestLinks implements RequestLinks {

    private final JdbcClient jdbc;

    JdbcRequestLinks(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<RequestLink> findFor(RequestId request) {
        return jdbc.sql("""
                        SELECT l.id, l.kind, l.direction, p.key AS service_key, r.number, r.summary,
                               s.id AS status_id, s.name AS status_name, s.category AS status_category
                        FROM (SELECT id, kind, 'OUTWARD' AS direction, to_id AS other_id, created_at
                              FROM request_links WHERE from_id = :request
                              UNION ALL
                              SELECT id, kind, 'INWARD', from_id, created_at
                              FROM request_links WHERE to_id = :request) l
                        JOIN service_requests r ON r.id = l.other_id
                        JOIN services p ON p.id = r.service_id
                        JOIN workflow_statuses s ON s.id = r.status_id
                        ORDER BY l.created_at, l.id
                        """)
                .param("request", request.value())
                .query((rs, row) -> new RequestLink(
                        new RequestLinkId(rs.getObject("id", UUID.class)),
                        LinkKind.valueOf(rs.getString("kind")),
                        RequestLink.Direction.valueOf(rs.getString("direction")),
                        new RequestLink.Linked(
                                new RequestKey(new ItServiceKey(rs.getString("service_key")), rs.getInt("number")),
                                rs.getString("summary"),
                                new WorkflowStatus(
                                        new StatusId(rs.getObject("status_id", UUID.class)),
                                        rs.getString("status_name"),
                                        StatusCategory.valueOf(rs.getString("status_category"))))))
                .list();
    }

    @Override
    public Map<RequestKey, RequestKey> targetsOf(Collection<RequestId> from, LinkKind kind) {
        return jdbc
                .sql("""
                        SELECT fs.key AS from_service, f.number AS from_number,
                               ts.key AS to_service, t.number AS to_number
                        FROM request_links l
                        JOIN service_requests f ON f.id = l.from_id
                        JOIN services fs ON fs.id = f.service_id
                        JOIN service_requests t ON t.id = l.to_id
                        JOIN services ts ON ts.id = t.service_id
                        WHERE l.kind = :kind AND l.from_id = ANY (:from)
                        """)
                .param("kind", kind.name())
                .param("from", from.stream().map(RequestId::value).toArray(UUID[]::new))
                .query((rs, row) -> Map.entry(
                        new RequestKey(new ItServiceKey(rs.getString("from_service")), rs.getInt("from_number")),
                        new RequestKey(new ItServiceKey(rs.getString("to_service")), rs.getInt("to_number"))))
                .list()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @Override
    public boolean linked(RequestId from, RequestId to) {
        return jdbc.sql("""
                        SELECT EXISTS (SELECT 1 FROM request_links
                                       WHERE (from_id = :from AND to_id = :to) OR (from_id = :to AND to_id = :from))
                        """)
                .param("from", from.value())
                .param("to", to.value())
                .query(Boolean.class)
                .single();
    }

    @Override
    public void add(RequestId from, RequestId to, LinkKind kind) {
        jdbc.sql("INSERT INTO request_links (from_id, to_id, kind) VALUES (:from, :to, :kind)")
                .param("from", from.value())
                .param("to", to.value())
                .param("kind", kind.name())
                .update();
    }

    @Override
    public void removeFrom(RequestId from, LinkKind kind) {
        jdbc.sql("DELETE FROM request_links WHERE from_id = :from AND kind = :kind")
                .param("from", from.value())
                .param("kind", kind.name())
                .update();
    }

    @Override
    public void removeUnfitting(RequestId request) {
        jdbc.sql("""
                        DELETE FROM request_links l
                        USING service_requests f, service_requests t
                        WHERE f.id = l.from_id AND t.id = l.to_id
                          AND (l.from_id = :request OR l.to_id = :request)
                          AND ((l.kind = 'CAUSED_BY'
                                AND NOT (f.work_category = 'INCIDENT' AND t.work_category = 'PROBLEM'))
                            OR (l.kind = 'FIXED_BY'
                                AND NOT (f.work_category = 'PROBLEM' AND t.work_category = 'CHANGE')))
                        """).param("request", request.value()).update();
    }

    @Override
    public boolean remove(RequestId request, RequestLinkId link) {
        return jdbc.sql("DELETE FROM request_links WHERE id = :id AND (from_id = :request OR to_id = :request)")
                        .param("id", link.value())
                        .param("request", request.value())
                        .update()
                > 0;
    }
}
