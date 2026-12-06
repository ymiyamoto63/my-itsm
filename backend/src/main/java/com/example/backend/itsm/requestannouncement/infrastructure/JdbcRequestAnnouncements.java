package com.example.backend.itsm.requestannouncement.infrastructure;

import com.example.backend.itsm.requestannouncement.application.RequestAnnouncements;
import com.example.backend.selfservice.announcement.domain.AnnouncementId;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRequestAnnouncements implements RequestAnnouncements {

    private final JdbcClient jdbc;

    JdbcRequestAnnouncements(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<AnnouncementId> announcementsOf(RequestId request) {
        return jdbc.sql("SELECT announcement_id FROM request_announcements WHERE request_id = :request")
                .param("request", request.value())
                .query((rs, row) -> new AnnouncementId(rs.getObject("announcement_id", UUID.class)))
                .list();
    }

    @Override
    public void link(RequestId request, AnnouncementId announcement) {
        jdbc.sql("""
                        INSERT INTO request_announcements (request_id, announcement_id)
                        VALUES (:request, :announcement)
                        """)
                .param("request", request.value())
                .param("announcement", announcement.value())
                .update();
    }
}
