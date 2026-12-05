package com.example.backend.selfservice.announcement.infrastructure;

import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcAnnouncements implements Announcements {

    private static final String SELECT = """
            SELECT a.id, p.key, a.title, a.body, a.tone, a.starts_at, a.ends_at
            FROM announcements a LEFT JOIN support_desks p ON p.id = a.support_desk_id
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
    public List<Announcement> findFor(@Nullable SupportDeskId supportDesk) {
        return jdbc.sql(SELECT + " WHERE a.support_desk_id IS NULL OR a.support_desk_id = :supportDesk" + ORDER)
                .param("supportDesk", supportDesk == null ? null : supportDesk.value(), Types.OTHER)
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
    public int count() {
        return jdbc.sql("SELECT count(*) FROM announcements")
                .query(Integer.class)
                .single();
    }

    @Override
    public Announcement insert(@Nullable SupportDeskId supportDesk, AnnouncementDraft draft) {
        UUID id = written(jdbc.sql("""
                        INSERT INTO announcements (support_desk_id, title, body, tone, starts_at, ends_at)
                        VALUES (:supportDesk, :title, :body, :tone, :startsAt, :endsAt)
                        RETURNING id
                        """), supportDesk, draft).query(UUID.class).single();
        return find(new AnnouncementId(id)).orElseThrow();
    }

    @Override
    public Announcement update(AnnouncementId id, @Nullable SupportDeskId supportDesk, AnnouncementDraft draft) {
        written(jdbc.sql("""
                        UPDATE announcements
                        SET support_desk_id = :supportDesk, title = :title, body = :body, tone = :tone,
                            starts_at = :startsAt, ends_at = :endsAt
                        WHERE id = :id
                        """), supportDesk, draft).param("id", id.value()).update();
        return find(id).orElseThrow();
    }

    @Override
    public void delete(AnnouncementId id) {
        jdbc.sql("DELETE FROM announcements WHERE id = :id")
                .param("id", id.value())
                .update();
    }

    private static JdbcClient.StatementSpec written(
            JdbcClient.StatementSpec statement, @Nullable SupportDeskId supportDesk, AnnouncementDraft draft) {
        Instant endsAt = draft.endsAt();
        return statement
                .param("supportDesk", supportDesk == null ? null : supportDesk.value(), Types.OTHER)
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
        return new Announcement(
                new AnnouncementId(rs.getObject("id", UUID.class)),
                new AnnouncementDraft(
                        key == null ? null : new SupportDeskKey(key),
                        rs.getString("title"),
                        rs.getString("body"),
                        Tone.valueOf(rs.getString("tone")),
                        rs.getObject("starts_at", OffsetDateTime.class).toInstant(),
                        endsAt == null ? null : endsAt.toInstant()));
    }
}
