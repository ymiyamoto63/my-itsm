package com.example.backend.servicedesk.replytemplate;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.servicedesk.replytemplate.application.ReplyTemplateLibrary;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ReplyTemplateApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String supportDeskKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("template.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("template.agent@example.com", "担当 花子", "AGENT");
        alice = signedIn("template.alice@example.com", "アリス", "CUSTOMER");
        supportDeskKey = "RT" + RUNS.incrementAndGet();
        assertThat(post(
                        "/api/support-desks",
                        Map.of("key", supportDeskKey, "name", "テンプレート", "description", ""),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    void agentsKeepTemplatesSortedByNameAndChangeThem() {
        String later = read(create("パスワード", "再設定のリンクを送りました。"), "$.id");
        assertThat(create(" VPN ", "  接続の手順です。  "))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of("name", "VPN", "body", "接続の手順です。")));

        assertThat(readAll(get(templatesPath(), agent), "$[*].name")).containsExactly("VPN", "パスワード");
        assertThat(create("VPN", "同じ名前")).hasStatus(HttpStatus.CONFLICT);

        assertThat(put(templatesPath() + "/" + later, Map.of("name", "初期化", "body", "新しい本文"), agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of("id", later, "name", "初期化", "body", "新しい本文")));
        assertThat(put(templatesPath() + "/" + later, Map.of("name", "VPN", "body", "本文"), agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(readAll(get(templatesPath(), agent), "$[*].name")).containsExactly("VPN", "初期化");

        assertThat(delete(templatesPath() + "/" + later, agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get(templatesPath(), agent), "$[*].name")).containsExactly("VPN");
        assertThat(delete(templatesPath() + "/" + later, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(templatesPath() + "/" + later, Map.of("name", "a", "body", "b"), agent))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aTemplateIsChangedOnlyThroughItsOwnSupportDesk() {
        String vpn = read(create("VPN", "接続の手順です。"), "$.id");
        String otherKey = supportDeskKey + "X";
        assertThat(post("/api/support-desks", Map.of("key", otherKey, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String otherPath = "/api/support-desks/" + otherKey + "/reply-templates/" + vpn;

        assertThat(put(otherPath, Map.of("name", "乗っ取り", "body", "b"), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(otherPath, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(templatesPath(), agent), "$[*].name")).containsExactly("VPN");
    }

    @Test
    void aTemplateFillsInTheRequestItIsUsedFor() {
        create("お礼", "{報告者} 様\n{依頼番号}「{要約}」を{担当者}が受け付けました。{自分} {不明}");
        String key = submit("VPN に {自分} で繋がらない");

        assertThat(get("/api/requests/" + key + "/reply-templates", agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[0].body")
                .isEqualTo("アリス 様\n" + key + "「VPN に {自分} で繋がらない」をが受け付けました。担当 花子 {不明}");

        assertThat(put(
                        "/api/requests/" + key + "/assignee",
                        Map.of("assigneeId", idOf("template.agent@example.com")),
                        agent))
                .hasStatusOk();
        assertThat(read(get("/api/requests/" + key + "/reply-templates", agent), "$[0].body"))
                .contains("を担当 花子が受け付けました");
        assertThat(get("/api/requests/" + supportDeskKey + "-999/reply-templates", agent))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void templatesHaveLimitsAndAreOnlyForStaff() {
        assertThat(create("", "本文")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create("名前", " ")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create("あ".repeat(101), "本文")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create("あ".repeat(100), "い".repeat(10_000))).hasStatus(HttpStatus.CREATED);
        assertThat(create("長い本文", "い".repeat(10_001))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/support-desks/NOPE/reply-templates", Map.of("name", "a", "body", "b"), agent))
                .hasStatus(HttpStatus.NOT_FOUND);

        String key = submit("お客様の依頼");
        assertThat(get(templatesPath(), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(templatesPath(), Map.of("name", "a", "body", "b"), alice))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/requests/" + key + "/reply-templates", alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void aSupportDeskHoldsALimitedNumberOfTemplates() {
        for (int i = 1; i < ReplyTemplateLibrary.MAX_TEMPLATES; i++) {
            jdbc.sql("""
                            INSERT INTO reply_templates (support_desk_id, name, body)
                            SELECT id, :name, '本文' FROM support_desks WHERE key = :key
                            """).param("name", "t" + i).param("key", supportDeskKey).update();
        }
        assertThat(create("最後", "本文")).hasStatus(HttpStatus.CREATED);
        assertThat(create("多すぎる", "本文")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private String templatesPath() {
        return "/api/support-desks/" + supportDeskKey + "/reply-templates";
    }

    private MvcTestResult create(String name, String body) {
        return post(templatesPath(), Map.of("name", name, "body", body), agent);
    }

    private String submit(String summary) {
        MvcTestResult created = post(
                "/api/support-desks/" + supportDeskKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
