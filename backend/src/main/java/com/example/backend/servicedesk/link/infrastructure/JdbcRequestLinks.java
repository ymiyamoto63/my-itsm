package com.example.backend.servicedesk.link.infrastructure;

import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.link.application.RequestLinks;
import com.example.backend.servicedesk.link.domain.LinkKind;
import com.example.backend.servicedesk.link.domain.RequestLink;
import com.example.backend.servicedesk.link.domain.RequestLinkId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.List;
import java.util.UUID;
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
                        SELECT l.id, l.kind, l.direction, p.key AS support_desk_key, r.number, r.summary,
                               s.id AS status_id, s.name AS status_name, s.category AS status_category
                        FROM (SELECT id, kind, 'OUTWARD' AS direction, to_id AS other_id, created_at
                              FROM request_links WHERE from_id = :request
                              UNION ALL
                              SELECT id, kind, 'INWARD', from_id, created_at
                              FROM request_links WHERE to_id = :request) l
                        JOIN service_requests r ON r.id = l.other_id
                        JOIN support_desks p ON p.id = r.support_desk_id
                        JOIN workflow_statuses s ON s.id = r.status_id
                        ORDER BY l.created_at, l.id
                        """)
                .param("request", request.value())
                .query((rs, row) -> new RequestLink(
                        new RequestLinkId(rs.getObject("id", UUID.class)),
                        LinkKind.valueOf(rs.getString("kind")),
                        RequestLink.Direction.valueOf(rs.getString("direction")),
                        new RequestLink.Linked(
                                new RequestKey(
                                        new SupportDeskKey(rs.getString("support_desk_key")), rs.getInt("number")),
                                rs.getString("summary"),
                                new WorkflowStatus(
                                        new StatusId(rs.getObject("status_id", UUID.class)),
                                        rs.getString("status_name"),
                                        StatusCategory.valueOf(rs.getString("status_category"))))))
                .list();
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
    public boolean remove(RequestId request, RequestLinkId link) {
        return jdbc.sql("DELETE FROM request_links WHERE id = :id AND (from_id = :request OR to_id = :request)")
                        .param("id", link.value())
                        .param("request", request.value())
                        .update()
                > 0;
    }
}
