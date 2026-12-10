package com.example.backend.platform.department.infrastructure;

import com.example.backend.platform.department.application.DepartmentDocumentStore;
import com.example.backend.platform.department.domain.DepartmentDocument;
import com.example.backend.platform.department.domain.DepartmentDocumentFile;
import com.example.backend.platform.department.domain.DepartmentDocumentId;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.department.domain.DocumentUpload;
import com.example.backend.platform.department.domain.FoundDocument;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.SearchTerms;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcDepartmentDocuments implements DepartmentDocumentStore {

    private static final String COLUMNS = """
            SELECT d.id, d.department_id, d.title, d.file_name, d.content_type, d.size_bytes,
                   d.text_content <> '' AS readable, d.uploader_id, u.display_name, d.uploaded_at""";
    private static final String TABLES = " FROM department_documents d LEFT JOIN users u ON u.id = d.uploader_id";
    private static final String SELECT = COLUMNS + TABLES;

    private final JdbcClient jdbc;

    JdbcDepartmentDocuments(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<DepartmentDocument> findByDepartment(DepartmentId department) {
        return jdbc.sql(SELECT + " WHERE d.department_id = :department ORDER BY d.uploaded_at DESC, d.id DESC")
                .param("department", department.value())
                .query((rs, rowNum) -> document(rs))
                .list();
    }

    @Override
    public Optional<DepartmentDocumentFile> find(DepartmentId department, DepartmentDocumentId id) {
        return jdbc.sql(COLUMNS + ", d.content" + TABLES + " WHERE d.department_id = :department AND d.id = :id")
                .param("department", department.value())
                .param("id", id.value())
                .query((rs, rowNum) -> new DepartmentDocumentFile(document(rs), rs.getBytes("content")))
                .optional();
    }

    @Override
    public List<FoundDocument> search(List<DepartmentId> departments, SearchTerms terms, int limit) {
        List<String> words = terms.terms();
        String matchesEveryTerm = IntStream.range(0, words.size())
                .mapToObj(i -> " AND (" + matches("d.title", i) + " OR " + matches("d.file_name", i) + " OR "
                        + matches("d.text_content", i) + ")")
                .collect(Collectors.joining());
        JdbcClient.StatementSpec statement = jdbc.sql(COLUMNS
                        + ", d.text_content, m.name AS department_name" + TABLES
                        + " JOIN departments m ON m.id = d.department_id WHERE d.department_id = ANY(:departments)"
                        + matchesEveryTerm + " ORDER BY d.uploaded_at DESC, d.id DESC LIMIT :limit")
                .param(
                        "departments",
                        departments.stream().map(DepartmentId::value).toArray(UUID[]::new))
                .param("limit", limit);
        for (int i = 0; i < words.size(); i++) {
            statement = statement.param("term" + i, "%" + escapeLike(words.get(i)) + "%");
        }
        return statement
                .query((rs, rowNum) ->
                        new FoundDocument(document(rs), rs.getString("department_name"), rs.getString("text_content")))
                .list();
    }

    private static String matches(String column, int term) {
        return "lower(normalize(" + column + ", NFKC)) LIKE :term" + term + " ESCAPE '\\'";
    }

    private static String escapeLike(String term) {
        return term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    @Override
    public int count(DepartmentId department) {
        return jdbc.sql("SELECT count(*) FROM department_documents WHERE department_id = :department")
                .param("department", department.value())
                .query(Integer.class)
                .single();
    }

    @Override
    public DepartmentDocument insert(DepartmentId department, DocumentUpload upload, String text, UserId uploader) {
        UUID id = jdbc.sql("""
                        INSERT INTO department_documents
                            (department_id, title, file_name, content_type, size_bytes, content, text_content, uploader_id)
                        VALUES (:department, :title, :fileName, :contentType, :size, :content, :text, :uploader)
                        RETURNING id
                        """)
                .param("department", department.value())
                .param("title", upload.title())
                .param("fileName", upload.fileName())
                .param("contentType", upload.contentType())
                .param("size", upload.size())
                .param("content", upload.content())
                .param("text", text)
                .param("uploader", uploader.value())
                .query(UUID.class)
                .single();
        return find(department, new DepartmentDocumentId(id)).orElseThrow().document();
    }

    @Override
    public void delete(DepartmentDocumentId id) {
        jdbc.sql("DELETE FROM department_documents WHERE id = :id")
                .param("id", id.value())
                .update();
    }

    private static DepartmentDocument document(ResultSet rs) throws SQLException {
        UUID uploader = rs.getObject("uploader_id", UUID.class);
        return new DepartmentDocument(
                new DepartmentDocumentId(rs.getObject("id", UUID.class)),
                new DepartmentId(rs.getObject("department_id", UUID.class)),
                rs.getString("title"),
                rs.getString("file_name"),
                rs.getString("content_type"),
                rs.getInt("size_bytes"),
                rs.getBoolean("readable"),
                uploader == null ? null : new Participant(new UserId(uploader), rs.getString("display_name")),
                rs.getObject("uploaded_at", OffsetDateTime.class).toInstant());
    }
}
