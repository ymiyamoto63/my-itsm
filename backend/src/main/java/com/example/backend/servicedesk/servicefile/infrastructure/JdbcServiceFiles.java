package com.example.backend.servicedesk.servicefile.infrastructure;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.Audience;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.Readership;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.AttachmentFile;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.servicefile.application.ServiceFiles;
import com.example.backend.servicedesk.servicefile.domain.FileKind;
import com.example.backend.servicedesk.servicefile.domain.FileState;
import com.example.backend.servicedesk.servicefile.domain.FoundServiceFile;
import com.example.backend.servicedesk.servicefile.domain.ServiceFile;
import com.example.backend.servicedesk.servicefile.domain.ServiceFileDraft;
import com.example.backend.servicedesk.servicefile.domain.ServiceFileId;
import com.example.backend.shared.domain.SearchTerms;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcServiceFiles implements ServiceFiles {

    private static final String SELECT = """
            SELECT f.id, f.title, f.kind, f.file_name, f.content_type, f.size, f.audience, f.state,
                   p.key AS request_service, r.number AS request_number,
                   f.uploader_id, u.display_name AS uploader_name, f.uploaded_at, f.expires_at,
                   ARRAY(
                       SELECT CASE WHEN c.company_id IS NULL
                                   THEN 'ORGANIZATION:' || c.organization_id
                                   ELSE 'COMPANY:' || c.company_id END
                       FROM service_file_customers c
                       WHERE c.file_id = f.id
                       ORDER BY 1) AS customers
            FROM service_files f
            JOIN users u ON u.id = f.uploader_id
            LEFT JOIN service_requests r ON r.id = f.approval_request_id
            LEFT JOIN services p ON p.id = r.service_id
            """;

    private final JdbcClient jdbc;

    JdbcServiceFiles(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ServiceFile> list(ItServiceId itService) {
        return jdbc.sql(SELECT + "WHERE f.service_id = :itService ORDER BY f.uploaded_at DESC, f.id")
                .param("itService", itService.value())
                .query(JdbcServiceFiles::file)
                .list();
    }

    @Override
    public Optional<ServiceFile> find(ItServiceId itService, ServiceFileId id) {
        return jdbc.sql(SELECT + "WHERE f.service_id = :itService AND f.id = :id")
                .param("itService", itService.value())
                .param("id", id.value())
                .query(JdbcServiceFiles::file)
                .optional();
    }

    @Override
    public byte[] content(ServiceFileId id) {
        return jdbc.sql("SELECT content FROM service_files WHERE id = :id")
                .param("id", id.value())
                .query((rs, rowNum) -> rs.getBytes("content"))
                .single();
    }

    @Override
    public ServiceFile insert(
            ItServiceId itService,
            ServiceFileDraft draft,
            AttachmentFile file,
            UserId uploader,
            String text,
            FileState state,
            @Nullable RequestId approvalRequest) {
        Attachment attachment = file.attachment();
        Instant expiresAt = draft.expiresAt();
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO service_files
                            (id, service_id, title, kind, file_name, content_type, size, content, text_content, audience,
                             state, approval_request_id, uploader_id, expires_at)
                        VALUES (:id, :itService, :title, :kind, :fileName, :contentType, :size, :content, :text,
                                :audience, :state, :request, :uploader, :expiresAt)
                        """)
                .param("id", id)
                .param("itService", itService.value())
                .param("title", draft.title())
                .param("kind", draft.kind().name())
                .param("fileName", attachment.fileName())
                .param("contentType", attachment.contentType())
                .param("size", attachment.size())
                .param("content", file.content())
                .param("text", text)
                .param("audience", draft.readership().audience().name())
                .param("state", state.name())
                .param("request", approvalRequest == null ? null : approvalRequest.value(), Types.OTHER)
                .param("uploader", uploader.value())
                .param(
                        "expiresAt",
                        expiresAt == null ? null : OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC),
                        Types.TIMESTAMP_WITH_TIMEZONE)
                .update();
        for (CustomerScopeId customer : draft.readership().customers()) {
            jdbc.sql("""
                            INSERT INTO service_file_customers (file_id, company_id, organization_id)
                            VALUES (:file, :company, :organization)
                            """)
                    .param("file", id)
                    .param("company", customer.kind() == CustomerScope.Kind.COMPANY ? customer.id() : null, Types.OTHER)
                    .param(
                            "organization",
                            customer.kind() == CustomerScope.Kind.ORGANIZATION ? customer.id() : null,
                            Types.OTHER)
                    .update();
        }
        return find(itService, new ServiceFileId(id)).orElseThrow();
    }

    @Override
    public List<FoundServiceFile> searchPublished(SearchTerms terms, Instant now, int limit) {
        List<String> words = terms.terms();
        String matchesEveryTerm = IntStream.range(0, words.size())
                .mapToObj(i -> " AND (" + matches("f.title", i) + " OR " + matches("f.file_name", i) + " OR "
                        + matches("f.text_content", i) + ")")
                .collect(Collectors.joining());
        JdbcClient.StatementSpec statement = jdbc.sql(SELECT.replace(
                                "SELECT f.id,",
                                "SELECT s.key AS service_key, s.name AS service_name, f.text_content, f.id,")
                        + "JOIN services s ON s.id = f.service_id WHERE f.state = :published"
                        + " AND (f.expires_at IS NULL OR f.expires_at > :now)" + matchesEveryTerm
                        + " ORDER BY f.uploaded_at DESC, f.id DESC LIMIT :limit")
                .param("published", FileState.PUBLISHED.name())
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .param("limit", limit);
        for (int i = 0; i < words.size(); i++) {
            statement = statement.param("term" + i, "%" + escapeLike(words.get(i)) + "%");
        }
        return statement
                .query((rs, rowNum) -> new FoundServiceFile(
                        file(rs, rowNum),
                        new ItServiceKey(rs.getString("service_key")),
                        rs.getString("service_name"),
                        rs.getString("text_content")))
                .list();
    }

    private static String matches(String column, int term) {
        return "lower(normalize(" + column + ", NFKC)) LIKE :term" + term + " ESCAPE '\\'";
    }

    private static String escapeLike(String term) {
        return term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    @Override
    public Optional<ServiceFileId> findAwaiting(RequestId approvalRequest) {
        return jdbc.sql("SELECT id FROM service_files WHERE approval_request_id = :request AND state = :awaiting")
                .param("request", approvalRequest.value())
                .param("awaiting", FileState.AWAITING_APPROVAL.name())
                .query((rs, rowNum) -> new ServiceFileId(rs.getObject("id", UUID.class)))
                .optional();
    }

    @Override
    public void conclude(ServiceFileId id, FileState state) {
        jdbc.sql("UPDATE service_files SET state = :state WHERE id = :id")
                .param("id", id.value())
                .param("state", state.name())
                .update();
    }

    @Override
    public void delete(ItServiceId itService, ServiceFileId id) {
        jdbc.sql("DELETE FROM service_files WHERE service_id = :itService AND id = :id")
                .param("itService", itService.value())
                .param("id", id.value())
                .update();
    }

    @Override
    public int countExpiredBefore(Instant before) {
        return jdbc.sql("SELECT count(*) FROM service_files WHERE expires_at < :before")
                .param("before", OffsetDateTime.ofInstant(before, ZoneOffset.UTC))
                .query(Integer.class)
                .single();
    }

    @Override
    public int deleteExpiredBefore(Instant before) {
        return jdbc.sql("DELETE FROM service_files WHERE expires_at < :before")
                .param("before", OffsetDateTime.ofInstant(before, ZoneOffset.UTC))
                .update();
    }

    private static ServiceFile file(ResultSet rs, int rowNum) throws SQLException {
        String requestService = rs.getString("request_service");
        return new ServiceFile(
                new ServiceFileId(rs.getObject("id", UUID.class)),
                rs.getString("title"),
                FileKind.valueOf(rs.getString("kind")),
                rs.getString("file_name"),
                rs.getString("content_type"),
                rs.getInt("size"),
                new Readership(Audience.valueOf(rs.getString("audience")), customersOf(rs)),
                FileState.valueOf(rs.getString("state")),
                requestService == null
                        ? null
                        : new RequestKey(new ItServiceKey(requestService), rs.getInt("request_number")),
                new Participant(new UserId(rs.getObject("uploader_id", UUID.class)), rs.getString("uploader_name")),
                rs.getObject("uploaded_at", OffsetDateTime.class).toInstant(),
                instantOf(rs.getObject("expires_at", OffsetDateTime.class)));
    }

    private static @Nullable Instant instantOf(@Nullable OffsetDateTime at) {
        return at == null ? null : at.toInstant();
    }

    private static List<CustomerScopeId> customersOf(ResultSet rs) throws SQLException {
        return Arrays.stream((String[]) rs.getArray("customers").getArray())
                .map(customer -> customer.split(":", 2))
                .map(parts -> new CustomerScopeId(CustomerScope.Kind.valueOf(parts[0]), UUID.fromString(parts[1])))
                .toList();
    }
}
