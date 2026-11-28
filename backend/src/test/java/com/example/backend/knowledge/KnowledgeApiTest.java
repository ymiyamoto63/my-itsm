package com.example.backend.knowledge;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class KnowledgeApiTest extends ApiTest {

    private static final AtomicInteger PROJECTS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String projectKey = "";
    private String articles = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("kb.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("kb.agent@example.com", "担当者", "AGENT");
        alice = signedIn("kb.alice@example.com", "アリス", "CUSTOMER");
        projectKey = "KB" + PROJECTS.incrementAndGet();
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "記事", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        articles = "/api/projects/" + projectKey + "/articles";
    }

    @Test
    void agentsWriteRewriteAndDeleteArticles() {
        MvcTestResult written = write(" VPN につながらない ", " 再起動してください。 ", false);
        assertThat(written).hasStatus(HttpStatus.CREATED);
        String id = read(written, "$.id");
        assertThat(written.getResponse().getHeader("Location")).isEqualTo(articles + "/" + id);
        assertThat(written).bodyJson().extractingPath("$.title").isEqualTo("VPN につながらない");
        assertThat(written).bodyJson().extractingPath("$.body").isEqualTo("再起動してください。");
        assertThat(written).bodyJson().extractingPath("$.published").isEqualTo(false);
        Instant writtenAt = Instant.parse(read(written, "$.updatedAt"));

        MvcTestResult rewritten =
                put(articles + "/" + id, Map.of("title", "VPN", "body", "設定を確認します。", "published", true), agent);
        assertThat(rewritten)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.published")
                .isEqualTo(true);
        assertThat(Instant.parse(read(rewritten, "$.updatedAt"))).isAfter(writtenAt);
        assertThat(get(articles + "/" + id, agent))
                .bodyJson()
                .extractingPath("$.body")
                .isEqualTo("設定を確認します。");

        assertThat(delete(articles + "/" + id, agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get(articles + "/" + id, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(articles + "/" + id, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(articles + "/" + id, Map.of("title", "x", "body", "x", "published", true), agent))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void staffSeeDraftsButCustomersOnlyReadPublishedArticles() {
        String draft = read(write("下書き", "まだ", false), "$.id");
        String published = read(write("公開", "どうぞ", true), "$.id");

        assertThat(readAll(get(articles, agent), "$[*].id")).containsExactly(published, draft);
        assertThat(readAll(get(articles, alice), "$[*].id")).containsExactly(published);
        assertThat(get(articles + "/" + published, alice)).hasStatusOk();
        assertThat(get(articles + "/" + draft, alice)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void articlesBelongToTheirProject() {
        String id = read(write("VPN", "再起動", true), "$.id");
        String otherKey = projectKey + "X";
        assertThat(post("/api/projects", Map.of("key", otherKey, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String other = "/api/projects/" + otherKey + "/articles/" + id;

        assertThat(get(other, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(other, Map.of("title", "x", "body", "x", "published", true), agent))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(other, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(articles + "/" + id, agent)).hasStatusOk();
        assertThat(get("/api/projects/NONE/articles", agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void onlyStaffWriteArticles() {
        String id = read(write("VPN", "再起動", true), "$.id");
        Map<String, Object> body = Map.of("title", "x", "body", "x", "published", true);

        assertThat(post(articles, body, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(articles + "/" + id, body, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(articles + "/" + id, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(articles, body, admin)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void titlesAndBodiesAreRequiredAndLimited() {
        assertThat(write(" ", "本文", false)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(write("題", " ", false)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(write("あ".repeat(121), "本文", false)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(write("あ".repeat(120), "あ".repeat(20_000), false)).hasStatus(HttpStatus.CREATED);
        assertThat(write("題", "あ".repeat(20_001), false)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(articles, Map.of("title", "題", "body", "本文"), agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult write(String title, String body, boolean published) {
        return post(articles, Map.of("title", title, "body", body, "published", published), agent);
    }
}
