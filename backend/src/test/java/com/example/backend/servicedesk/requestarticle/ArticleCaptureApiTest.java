package com.example.backend.servicedesk.requestarticle;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.servicedesk.requestarticle.application.ArticleCapture;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ArticleCaptureApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String itService = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("capture.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("capture.agent@example.com", "担当 花子", "AGENT");
        alice = signedIn("capture.alice@example.com", "アリス", "CUSTOMER");
        itService = "KC" + RUNS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itService, "name", "記事 " + itService, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itService + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-75", value = "スタッフは解決した依頼から、症状と最後の公開の返信を載せた非公開の記事の下書きを作れ、社内メモとお客様の返信は載せない")
    void aResolvedRequestBecomesAnUnpublishedArticleWithItsSymptomAndTheLastPublicReply() {
        String key = submit("VPN に繋がらない", "在宅で VPN のアプリがタイムアウトする");
        assertThat(comment(key, "最初の案内です", false)).hasStatus(HttpStatus.CREATED);
        assertThat(comment(key, "証明書を入れ直すと繋がります", false)).hasStatus(HttpStatus.CREATED);
        assertThat(comment(key, "社内のメモ", true)).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/requests/" + key + "/replies", Map.of("body", "ありがとうございました"), alice))
                .hasStatus(HttpStatus.CREATED);
        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();

        MvcTestResult created = post(path(key), Map.of(), agent);
        assertThat(created)
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .isLenientlyEqualTo("{\"title\": \"VPN に繋がらない\", \"published\": false}");
        String id = read(created, "$.id");
        String body = read(get("/api/services/" + itService + "/articles/" + id, agent), "$.body");
        assertThat(body)
                .startsWith("依頼 " + key + " から作った下書きです。")
                .contains("## 症状\n在宅で VPN のアプリがタイムアウトする")
                .contains("## 対応\n証明書を入れ直すと繋がります")
                .doesNotContain("社内のメモ")
                .doesNotContain("ありがとうございました");
        assertThat(get("/api/services/" + itService + "/articles/" + id, alice)).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(readAll(get(path(key), agent), "$[*].id")).containsExactly(id);
        assertThat(put(
                        "/api/services/" + itService + "/articles/" + id,
                        Map.of(
                                "title",
                                "VPN の証明書",
                                "body",
                                "入れ直す",
                                "published",
                                true,
                                "audience",
                                "CONTRACTED",
                                "customers",
                                List.of()),
                        agent))
                .hasStatusOk();
        assertThat(get(path(key), agent))
                .bodyJson()
                .isLenientlyEqualTo("[{\"title\": \"VPN の証明書\", \"published\": true}]");
        assertThat(delete("/api/services/" + itService + "/articles/" + id, agent))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get(path(key), agent), "$[*].id")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-77", value = "長い件名と本文は、記事の題名 120 文字・各節 9,000 文字に、末尾を「…」にして切り詰める")
    void theLongestRequestAndReplyStillMakeAnArticle() {
        String key = submit("要".repeat(255), "詳".repeat(10_000));
        assertThat(comment(key, "返".repeat(10_000), false)).hasStatus(HttpStatus.CREATED);
        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();

        MvcTestResult created = post(path(key), Map.of(), agent);

        assertThat(created).hasStatus(HttpStatus.CREATED);
        String article = "/api/services/" + itService + "/articles/" + read(created, "$.id");
        assertThat(read(get(article, agent), "$.title")).isEqualTo("要".repeat(119) + "…");
        assertThat(read(get(article, agent), "$.body"))
                .contains("## 症状\n" + "詳".repeat(8_999) + "…\n")
                .contains("## 対応\n" + "返".repeat(8_999) + "…");
    }

    @Test
    @Requirement(id = "R69-0-75")
    void withoutDetailsOrAReplyTheOutlineLeavesPlaceholders() {
        String key = submit("プリンターが詰まる", "");
        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();

        String id = read(post(path(key), Map.of(), agent), "$.id");

        assertThat(read(get("/api/services/" + itService + "/articles/" + id, agent), "$.body"))
                .contains("## 症状\nプリンターが詰まる")
                .contains("## 対応\nここに対応の手順を書いてください。");
    }

    @Test
    @Requirement(id = "R69-0-76", value = "記事を作れるのは解決した依頼からだけで、1 つの依頼から 10 件までで、お客様は作れない")
    void onlyStaffMakeArticlesFromResolvedRequestsTheySee() {
        String key = submit("メールが遅い", "");
        assertThat(post(path(key), Map.of(), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();
        assertThat(post(path(key), Map.of(), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(path(key), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(path(itService + "-999"), Map.of(), agent)).hasStatus(HttpStatus.NOT_FOUND);
        handOnlyTo(itService, List.of("capture.agent@example.com"), admin);
        RequestPostProcessor outsider = signedIn("capture.outsider@example.com", "別の担当", "AGENT");
        assertThat(post(path(key), Map.of(), outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(path(key), outsider)).hasStatus(HttpStatus.NOT_FOUND);

        for (int i = 0; i < ArticleCapture.MAX_PER_REQUEST; i++) {
            assertThat(post(path(key), Map.of(), agent)).hasStatus(HttpStatus.CREATED);
        }
        assertThat(post(path(key), Map.of(), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get(path(key), admin), "$[*].id")).hasSize(ArticleCapture.MAX_PER_REQUEST);
    }

    private String path(String key) {
        return "/api/requests/" + key + "/articles";
    }

    private MvcTestResult comment(String key, String body, boolean internal) {
        return post("/api/requests/" + key + "/comments", Map.of("body", body, "internal", internal), agent);
    }

    private String submit(String summary, String details) {
        MvcTestResult created = post(
                "/api/services/" + itService + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", details, "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
