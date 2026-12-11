package com.example.backend.servicedesk.request.infrastructure;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.request.application.Attachments;
import com.example.backend.servicedesk.request.application.StoredAttachment;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.AttachmentFile;
import com.example.backend.servicedesk.request.domain.AttachmentId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcAttachments implements Attachments {

    private final JdbcClient jdbc;
    private final Clock clock;

    JdbcAttachments(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public void store(UserId uploader, Attachment attachment, byte[] content) {
        jdbc.sql("""
                        INSERT INTO attachments (id, uploader_id, file_name, content_type, size_bytes, content)
                        VALUES (:id, :uploader, :name, :type, :size, :content)
                        """)
                .param("id", attachment.id().value())
                .param("uploader", uploader.value())
                .param("name", attachment.fileName())
                .param("type", attachment.contentType())
                .param("size", attachment.size())
                .param("content", content)
                .update();
    }

    @Override
    public void deleteStalePending(UserId uploader) {
        jdbc.sql("""
                        DELETE FROM attachments
                        WHERE uploader_id = :uploader AND activity_id IS NULL AND request_id IS NULL AND uploaded_at < :now - interval '1 day'
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("uploader", uploader.value())
                .update();
    }

    @Override
    public int countPending(UserId uploader) {
        return jdbc.sql("""
                        SELECT count(*) FROM attachments
                        WHERE uploader_id = :uploader AND activity_id IS NULL AND request_id IS NULL
                        """)
                .param("uploader", uploader.value())
                .query(Integer.class)
                .single();
    }

    @Override
    public void deletePending(UserId uploader, AttachmentId id) {
        jdbc.sql("""
                        DELETE FROM attachments
                        WHERE uploader_id = :uploader AND activity_id IS NULL AND request_id IS NULL AND id = :id
                        """)
                .param("uploader", uploader.value())
                .param("id", id.value())
                .update();
    }

    @Override
    public List<Attachment> findPending(UserId uploader, List<AttachmentId> ids) {
        return jdbc.sql("""
                        SELECT id, file_name, content_type, size_bytes
                        FROM attachments
                        WHERE uploader_id = :uploader AND activity_id IS NULL AND request_id IS NULL AND id = ANY(:ids)
                        ORDER BY uploaded_at, id
                        """)
                .param("uploader", uploader.value())
                .param("ids", ids.stream().map(AttachmentId::value).toArray(UUID[]::new))
                .query((rs, rowNum) -> map(rs))
                .list();
    }

    @Override
    public Optional<StoredAttachment> find(AttachmentId id) {
        return jdbc.sql("""
                        SELECT t.id, t.file_name, t.content_type, t.size_bytes, t.content, t.uploader_id, t.request_id IS NOT NULL AS on_request,
                               p.key || '-' || r.number AS request_key
                        FROM attachments t
                        LEFT JOIN request_activity a ON a.id = t.activity_id
                        LEFT JOIN service_requests r ON r.id = COALESCE(t.request_id, a.request_id)
                        LEFT JOIN services p ON p.id = r.service_id
                        WHERE t.id = :id
                        """)
                .param("id", id.value())
                .query((rs, rowNum) -> {
                    String request = rs.getString("request_key");
                    return new StoredAttachment(
                            new AttachmentFile(map(rs), rs.getBytes("content")),
                            new UserId(rs.getObject("uploader_id", UUID.class)),
                            request == null ? null : RequestKey.parse(request),
                            rs.getBoolean("on_request"));
                })
                .optional();
    }

    @Override
    public void attachToRequest(RequestId request, List<Attachment> attachments) {
        jdbc.sql(
                        "UPDATE attachments SET request_id = :request WHERE id = ANY(:ids) AND request_id IS NULL AND activity_id IS NULL")
                .param("request", request.value())
                .param(
                        "ids",
                        attachments.stream()
                                .map(attachment -> attachment.id().value())
                                .toArray(UUID[]::new))
                .update();
    }

    @Override
    public List<Attachment> findByRequest(RequestId request) {
        return jdbc.sql("""
                        SELECT id, file_name, content_type, size_bytes
                        FROM attachments
                        WHERE request_id = :request
                        ORDER BY uploaded_at, id
                        """)
                .param("request", request.value())
                .query((rs, rowNum) -> map(rs))
                .list();
    }

    static Attachment map(ResultSet rs) throws SQLException {
        return new Attachment(
                new AttachmentId(rs.getObject("id", UUID.class)),
                rs.getString("file_name"),
                rs.getString("content_type"),
                rs.getInt("size_bytes"));
    }
}
