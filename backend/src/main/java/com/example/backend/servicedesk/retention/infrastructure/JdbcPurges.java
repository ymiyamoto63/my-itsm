package com.example.backend.servicedesk.retention.infrastructure;

import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.retention.application.Purges;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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
    public void waitForHoldsBeingPlaced() {
        jdbc.sql("LOCK TABLE legal_holds IN SHARE MODE").update();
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

    private static final String COMPANY_REQUESTS = """
            SELECT r.id FROM service_requests r
            LEFT JOIN organizations shared ON shared.id = r.shared_with
            LEFT JOIN contracts contract ON contract.id = r.contract_id
            LEFT JOIN organizations party ON party.id = contract.organization_id
            WHERE (r.shared_with_company = :company
                OR shared.company_id = :company
                OR contract.company_id = :company
                OR party.company_id = :company
                OR r.reporter_id IN (%%s))
              AND NOT EXISTS (
                  SELECT 1 FROM customer_companies other
                  WHERE other.id IN (
                          r.shared_with_company, shared.company_id, contract.company_id, party.company_id)
                    AND (other.id <> ALL(:ended)
                        OR EXISTS (SELECT 1 FROM legal_holds h WHERE h.company_id = other.id)))
              AND r.id NOT IN (%s)
            """.formatted(HELD_REQUESTS);

    private static final String ONLY_THEIR_CUSTOMERS = """
            SELECT u.id FROM users u
            WHERE u.role = 'CUSTOMER'
              AND EXISTS (
                  SELECT 1 FROM organization_members m JOIN organizations o ON o.id = m.organization_id
                  WHERE m.user_id = u.id AND o.company_id = :company)
              AND NOT EXISTS (
                  SELECT 1 FROM organization_members m JOIN organizations o ON o.id = m.organization_id
                  WHERE m.user_id = u.id AND o.company_id <> :company)
            """;

    private static final String ANONYMIZED_DOMAIN = "anonymized.invalid";

    @Override
    public Optional<String> unheldCompanyWithData(CustomerCompanyId company, List<CustomerCompanyId> ended) {
        return jdbc.sql("""
                        SELECT c.name FROM customer_companies c
                        WHERE c.id = :company
                          AND NOT EXISTS (SELECT 1 FROM legal_holds h WHERE h.company_id = c.id)
                          AND (EXISTS (%s)
                              OR EXISTS (
                                  SELECT 1 FROM assets a
                                  WHERE a.company_id = c.id
                                     OR a.organization_id IN (SELECT o.id FROM organizations o WHERE o.company_id = c.id))
                              OR EXISTS (
                                  SELECT 1 FROM users u WHERE u.id IN (%s) AND u.email NOT LIKE :anonymized))
                        """.formatted(COMPANY_REQUESTS.formatted(ONLY_THEIR_CUSTOMERS), ONLY_THEIR_CUSTOMERS))
                .param("company", company.value())
                .param("ended", idsOf(ended))
                .param("anonymized", "%@" + ANONYMIZED_DOMAIN)
                .query(String.class)
                .optional();
    }

    @Override
    public List<RequestKey> deleteRequestsOf(CustomerCompanyId company, List<CustomerCompanyId> ended) {
        return jdbc.sql("""
                        WITH deleted AS (
                            DELETE FROM service_requests WHERE id IN (%s)
                            RETURNING service_id, number)
                        SELECT s.key, deleted.number FROM deleted JOIN services s ON s.id = deleted.service_id
                        ORDER BY s.key, deleted.number
                        """.formatted(COMPANY_REQUESTS.formatted(ONLY_THEIR_CUSTOMERS)))
                .param("company", company.value())
                .param("ended", idsOf(ended))
                .query((rs, row) -> new RequestKey(new ItServiceKey(rs.getString("key")), rs.getInt("number")))
                .list();
    }

    @Override
    public int anonymizeCustomersOf(CustomerCompanyId company, Instant now) {
        return jdbc.sql("""
                        UPDATE users SET display_name = :name, email = 'deleted-' || id || '@' || :domain,
                            password_hash = NULL, deactivated_at = coalesce(deactivated_at, :now)
                        WHERE id IN (%s) AND email NOT LIKE :anonymized
                        """.formatted(ONLY_THEIR_CUSTOMERS))
                .param("company", company.value())
                .param("name", "削除したお客様")
                .param("domain", ANONYMIZED_DOMAIN)
                .param("anonymized", "%@" + ANONYMIZED_DOMAIN)
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .update();
    }

    private static UUID[] idsOf(List<CustomerCompanyId> companies) {
        return companies.stream().map(CustomerCompanyId::value).toArray(UUID[]::new);
    }
}
