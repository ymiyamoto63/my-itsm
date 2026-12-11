package com.example.backend.servicedesk.retention.infrastructure;

import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.retention.application.Purges;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcPurges implements Purges {

    private static final String HELD_REQUESTS = """
            SELECT h.request_id FROM legal_holds h WHERE h.request_id IS NOT NULL
            UNION
            SELECT r.id FROM service_requests r
            JOIN legal_holds h ON h.company_id = r.shared_with_company
                OR EXISTS (SELECT 1 FROM organizations o WHERE o.id = r.shared_with AND o.company_id = h.company_id)
                OR EXISTS (
                    SELECT 1 FROM organization_members m JOIN organizations o ON o.id = m.organization_id
                    WHERE m.user_id = r.reporter_id AND o.company_id = h.company_id)
            """;

    private static final String DUE_REQUESTS = """
            SELECT r.id FROM service_requests r
            JOIN workflow_statuses status ON status.id = r.status_id
            WHERE status.category = ANY(:done) AND r.updated_at < :doneBefore
              AND r.id NOT IN (%s)
            """.formatted(HELD_REQUESTS);

    private static final String DUE_ATTACHMENTS = """
            SELECT a.id FROM attachments a
            LEFT JOIN request_activity activity ON activity.id = a.activity_id
            WHERE a.uploaded_at < :uploadedBefore
              AND (coalesce(a.request_id, activity.request_id) IS NULL
                  OR coalesce(a.request_id, activity.request_id) NOT IN (%s))
            """.formatted(HELD_REQUESTS);

    private static final String[] DONE = Arrays.stream(StatusCategory.values())
            .filter(category -> !category.isOpen())
            .map(Enum::name)
            .toArray(String[]::new);

    private final JdbcClient jdbc;

    JdbcPurges(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public int countRequests(Instant doneBefore) {
        return jdbc.sql("SELECT count(*) FROM (" + DUE_REQUESTS + ") due")
                .param("done", DONE)
                .param("doneBefore", OffsetDateTime.ofInstant(doneBefore, ZoneOffset.UTC))
                .query(Integer.class)
                .single();
    }

    @Override
    public int countAttachments(Instant uploadedBefore, Instant requestsDoneBefore) {
        return jdbc.sql("""
                        SELECT count(*) FROM attachments a
                        LEFT JOIN request_activity activity ON activity.id = a.activity_id
                        WHERE a.id IN (%s)
                          AND (coalesce(a.request_id, activity.request_id) IS NULL
                              OR coalesce(a.request_id, activity.request_id) NOT IN (%s))
                        """.formatted(DUE_ATTACHMENTS, DUE_REQUESTS))
                .param("done", DONE)
                .param("doneBefore", OffsetDateTime.ofInstant(requestsDoneBefore, ZoneOffset.UTC))
                .param("uploadedBefore", OffsetDateTime.ofInstant(uploadedBefore, ZoneOffset.UTC))
                .query(Integer.class)
                .single();
    }

    @Override
    public List<RequestKey> deleteRequests(Instant doneBefore) {
        return jdbc.sql("""
                        WITH deleted AS (
                            DELETE FROM service_requests WHERE id IN (%s)
                            RETURNING service_id, number)
                        SELECT s.key, deleted.number FROM deleted JOIN services s ON s.id = deleted.service_id
                        ORDER BY s.key, deleted.number
                        """.formatted(DUE_REQUESTS))
                .param("done", DONE)
                .param("doneBefore", OffsetDateTime.ofInstant(doneBefore, ZoneOffset.UTC))
                .query((rs, row) -> new RequestKey(new ItServiceKey(rs.getString("key")), rs.getInt("number")))
                .list();
    }

    @Override
    public int deleteAttachments(Instant uploadedBefore) {
        return jdbc.sql("DELETE FROM attachments WHERE id IN (" + DUE_ATTACHMENTS + ")")
                .param("uploadedBefore", OffsetDateTime.ofInstant(uploadedBefore, ZoneOffset.UTC))
                .update();
    }
}
