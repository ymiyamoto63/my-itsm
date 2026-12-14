package com.example.backend.servicedesk.request.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class RequestCommentTableTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor agent;
    private String key = "";

    @BeforeEach
    void setUp() {
        String run = RUNS.incrementAndGet() + "x" + System.nanoTime();
        RequestPostProcessor admin = signedIn("comments.admin." + run + "@example.com", "管理 太郎", "ADMIN");
        agent = signedIn("comments.agent." + run + "@example.com", "担当 花子", "AGENT");
        RequestPostProcessor alice = signedIn("comments.alice." + run + "@example.com", "アリス", "CUSTOMER");
        String itServiceKey = "CT" + RUNS.get();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "コメントの表", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        key = read(
                post(
                        "/api/services/" + itServiceKey + "/requests",
                        Map.of("requestTypeId", typeId, "summary", "困っています", "details", "", "answers", Map.of()),
                        alice),
                "$.key");
    }

    @Test
    void aCommentKeepsItsContentInTheCommentTableBesideItsPlaceInTheHistory() {
        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "確認します", "internal", true), agent))
                .hasStatus(HttpStatus.CREATED);

        assertThat(jdbc.sql("""
                        SELECT a.kind || ' ' || c.body || ' ' || c.internal
                        FROM request_activity a
                        JOIN request_comments c ON c.activity_id = a.id
                        WHERE a.request_id = :request
                        """)
                        .param("request", requestId())
                        .query(String.class)
                        .list())
                .containsExactly("COMMENTED 確認します true");
    }

    @Test
    @Requirement(id = "I15", value = "コメントの中身・メンション・添付は、種類がコメントの履歴にだけ付き、ほかの種類の履歴には DB が付けさせない")
    void onlyACommentCanHaveCommentContentMentionsOrAttachments() {
        assertThat(transition(key, "IN_PROGRESS", agent)).hasStatus(HttpStatus.OK);
        UUID statusChange = jdbc.sql(
                        "SELECT id FROM request_activity WHERE request_id = :request AND kind = 'STATUS_CHANGED'")
                .param("request", requestId())
                .query(UUID.class)
                .single();

        assertThatThrownBy(() -> jdbc.sql(
                                "INSERT INTO request_comments (activity_id, kind, body) VALUES (:id, 'COMMENTED', '本文')")
                        .param("id", statusChange)
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.sql(
                                "INSERT INTO request_comments (activity_id, kind, body) VALUES (:id, 'STATUS_CHANGED', '本文')")
                        .param("id", statusChange)
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.sql(
                                "INSERT INTO activity_mentions (activity_id, user_id) SELECT :id, reporter_id FROM service_requests WHERE id = :request")
                        .param("id", statusChange)
                        .param("request", requestId())
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.sql("""
                                INSERT INTO attachments (id, uploader_id, activity_id, file_name, content_type, size_bytes, content)
                                SELECT uuidv7(), reporter_id, :id, 'a.txt', 'text/plain', 1, 'a'::bytea
                                FROM service_requests WHERE id = :request
                                """)
                        .param("id", statusChange)
                        .param("request", requestId())
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private UUID requestId() {
        int dash = key.lastIndexOf('-');
        return jdbc.sql("""
                        SELECT r.id FROM service_requests r JOIN services p ON p.id = r.service_id
                        WHERE p.key = :itService AND r.number = :number
                        """)
                .param("itService", key.substring(0, dash))
                .param("number", Integer.parseInt(key.substring(dash + 1)))
                .query(UUID.class)
                .single();
    }
}
