package com.example.backend.selfservice.announcement.infrastructure;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.selfservice.announcement.application.Announcements;
import com.example.backend.selfservice.announcement.domain.Announcement;
import com.example.backend.selfservice.announcement.domain.AnnouncementDraft;
import com.example.backend.selfservice.announcement.domain.AnnouncementId;
import com.example.backend.selfservice.announcement.domain.Tone;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcAnnouncements implements Announcements {

    private static final String SELECT = """
            SELECT a.id, p.key, a.title, a.body, a.tone, a.starts_at, a.ends_at, a.notified_at,
                   ARRAY(
                       SELECT CASE WHEN c.company_id IS NULL
                                   THEN 'ORGANIZATION:' || c.organization_id
                                   ELSE 'COMPANY:' || c.company_id END
                       FROM announcement_customers c
                       WHERE c.announcement_id = a.id
                       ORDER BY 1) AS customers
            FROM announcements a LEFT JOIN services p ON p.id = a.service_id
            """;
    private static final String ORDER = " ORDER BY a.starts_at DESC, a.id DESC";

    private final JdbcClient jdbc;

    JdbcAnnouncements(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Announcement> findAll() {
        return jdbc.sql(SELECT + ORDER).query(JdbcAnnouncements::map).list();
    }

    @Override
    public List<Announcement> findFor(Collection<ItServiceId> itServices) {
        return jdbc.sql(SELECT + " WHERE a.service_id IS NULL OR a.service_id = ANY(:itServices)" + ORDER)
                .param("itServices", itServices.stream().map(ItServiceId::value).toArray(UUID[]::new))
                .query(JdbcAnnouncements::map)
                .list();
    }

    @Override
    public List<Announcement> findOutages(ItServiceId itService, Instant from, Instant to) {
        return jdbc.sql(SELECT + """
                         WHERE a.service_id = :itService AND a.tone = 'OUTAGE'
                           AND a.starts_at < :to AND (a.ends_at IS NULL OR a.ends_at > :from)
                        """ + ORDER)
                .param("itService", itService.value())
                .param("from", OffsetDateTime.ofInstant(from, ZoneOffset.UTC))
                .param("to", OffsetDateTime.ofInstant(to, ZoneOffset.UTC))
                .query(JdbcAnnouncements::map)
                .list();
    }

    @Override
    public Optional<Announcement> find(AnnouncementId id) {
        return jdbc.sql(SELECT + " WHERE a.id = :id")
                .param("id", id.value())
                .query(JdbcAnnouncements::map)
                .optional();
    }

    @Override
    public List<Announcement> findByIds(Collection<AnnouncementId> ids) {
        return jdbc.sql(SELECT + " WHERE a.id = ANY(:ids)" + ORDER)
                .param("ids", ids.stream().map(AnnouncementId::value).toArray(UUID[]::new))
                .query(JdbcAnnouncements::map)
                .list();
    }

    @Override
    public int count() {
        return jdbc.sql("SELECT count(*) FROM announcements")
                .query(Integer.class)
                .single();
    }

    @Override
    public Announcement insert(@Nullable ItServiceId itService, AnnouncementDraft draft) {
        UUID id = written(jdbc.sql("""
                        INSERT INTO announcements (service_id, title, body, tone, starts_at, ends_at)
                        VALUES (:itService, :title, :body, :tone, :startsAt, :endsAt)
                        RETURNING id
                        """), itService, draft).query(UUID.class).single();
        replaceCustomers(id, draft);
        return find(new AnnouncementId(id)).orElseThrow();
    }

    @Override
    public Announcement update(AnnouncementId id, @Nullable ItServiceId itService, AnnouncementDraft draft) {
        written(jdbc.sql("""
                        UPDATE announcements
                        SET service_id = :itService, title = :title, body = :body, tone = :tone,
                            starts_at = :startsAt, ends_at = :endsAt
                        WHERE id = :id
                        """), itService, draft).param("id", id.value()).update();
        replaceCustomers(id.value(), draft);
        return find(id).orElseThrow();
    }

    @Override
    public void markNotified(AnnouncementId id, Instant at) {
        jdbc.sql("UPDATE announcements SET notified_at = :at WHERE id = :id")
                .param("at", OffsetDateTime.ofInstant(at, ZoneOffset.UTC))
                .param("id", id.value())
                .update();
    }

    @Override
    public void delete(AnnouncementId id) {
        jdbc.sql("DELETE FROM announcements WHERE id = :id")
                .param("id", id.value())
                .update();
    }

    private void replaceCustomers(UUID announcement, AnnouncementDraft draft) {
        jdbc.sql("DELETE FROM announcement_customers WHERE announcement_id = :announcement")
                .param("announcement", announcement)
                .update();
        for (CustomerScopeId customer : draft.customers()) {
            jdbc.sql("""
                            INSERT INTO announcement_customers (announcement_id, company_id, organization_id)
                            VALUES (:announcement, :company, :organization)
                            """)
                    .param("announcement", announcement)
                    .param("company", customer.kind() == CustomerScope.Kind.COMPANY ? customer.id() : null, Types.OTHER)
                    .param(
                            "organization",
                            customer.kind() == CustomerScope.Kind.ORGANIZATION ? customer.id() : null,
                            Types.OTHER)
                    .update();
        }
    }

    private static List<CustomerScopeId> customersOf(ResultSet rs) throws SQLException {
        return Arrays.stream((String[]) rs.getArray("customers").getArray())
                .map(customer -> customer.split(":", 2))
                .map(parts -> new CustomerScopeId(CustomerScope.Kind.valueOf(parts[0]), UUID.fromString(parts[1])))
                .toList();
    }

    private static JdbcClient.StatementSpec written(
            JdbcClient.StatementSpec statement, @Nullable ItServiceId itService, AnnouncementDraft draft) {
        Instant endsAt = draft.endsAt();
        return statement
                .param("itService", itService == null ? null : itService.value(), Types.OTHER)
                .param("title", draft.title())
                .param("body", draft.body())
                .param("tone", draft.tone().name())
                .param("startsAt", OffsetDateTime.ofInstant(draft.startsAt(), ZoneOffset.UTC))
                .param(
                        "endsAt",
                        endsAt == null ? null : OffsetDateTime.ofInstant(endsAt, ZoneOffset.UTC),
                        Types.TIMESTAMP_WITH_TIMEZONE);
    }

    private static Announcement map(ResultSet rs, int row) throws SQLException {
        String key = rs.getString("key");
        OffsetDateTime endsAt = rs.getObject("ends_at", OffsetDateTime.class);
        OffsetDateTime notifiedAt = rs.getObject("notified_at", OffsetDateTime.class);
        return new Announcement(
                new AnnouncementId(rs.getObject("id", UUID.class)),
                new AnnouncementDraft(
                        key == null ? null : new ItServiceKey(key),
                        customersOf(rs),
                        rs.getString("title"),
                        rs.getString("body"),
                        Tone.valueOf(rs.getString("tone")),
                        rs.getObject("starts_at", OffsetDateTime.class).toInstant(),
                        endsAt == null ? null : endsAt.toInstant()),
                notifiedAt == null ? null : notifiedAt.toInstant());
    }
}
