package com.example.backend.servicedesk.replytemplate;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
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
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("template.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("template.agent@example.com", "担当 花子", "AGENT");
        alice = signedIn("template.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = "RT" + RUNS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "テンプレート", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-70", value = "エージェントはサービスごとに返信のテンプレートを作り・変え・消せ、名前の順に並び、同じサービスで名前は重ならない")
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
    @Requirement(id = "R69-0-71", value = "返信のテンプレートは、それを持つサービスからしか変えることも消すこともできない")
    void aTemplateIsChangedOnlyThroughItsOwnItService() {
        String vpn = read(create("VPN", "接続の手順です。"), "$.id");
        String otherKey = itServiceKey + "X";
        assertThat(post("/api/services", Map.of("key", otherKey, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String otherPath = "/api/services/" + otherKey + "/reply-templates/" + vpn;

        assertThat(put(otherPath, Map.of("name", "乗っ取り", "body", "b"), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(otherPath, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(templatesPath(), agent), "$[*].name")).containsExactly("VPN");
    }

    @Test
    @Requirement(id = "R69-0-72", value = "返信のテンプレートの {報告者}・{担当者}・{自分}・{依頼番号}・{件名} は、貼り付ける依頼の値に置き換わる")
    void aTemplateFillsInTheRequestItIsUsedFor() {
        create("お礼", "{報告者} 様\n{依頼番号}「{件名}」を{担当者}が受け付けました。{自分} {不明}");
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
        assertThat(get("/api/requests/" + itServiceKey + "-999/reply-templates", agent))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-73", value = "返信のテンプレートは名前 100 文字・本文 10,000 文字までで、スタッフだけが使える")
    void templatesHaveLimitsAndAreOnlyForStaff() {
        assertThat(create("", "本文")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create("名前", " ")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create("あ".repeat(101), "本文")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create("あ".repeat(100), "い".repeat(10_000))).hasStatus(HttpStatus.CREATED);
        assertThat(create("長い本文", "い".repeat(10_001))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/services/NOPE/reply-templates", Map.of("name", "a", "body", "b"), agent))
                .hasStatus(HttpStatus.NOT_FOUND);

        String key = submit("お客様の依頼");
        assertThat(get(templatesPath(), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(templatesPath(), Map.of("name", "a", "body", "b"), alice))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/requests/" + key + "/reply-templates", alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-74", value = "1 つのサービスの返信のテンプレートは 200 件まで")
    void aItServiceHoldsALimitedNumberOfTemplates() {
        for (int i = 1; i < ReplyTemplateLibrary.MAX_TEMPLATES; i++) {
            jdbc.sql("""
                            INSERT INTO reply_templates (service_id, name, body)
                            SELECT id, :name, '本文' FROM services WHERE key = :key
                            """).param("name", "t" + i).param("key", itServiceKey).update();
        }
        assertThat(create("最後", "本文")).hasStatus(HttpStatus.CREATED);
        assertThat(create("多すぎる", "本文")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private String templatesPath() {
        return "/api/services/" + itServiceKey + "/reply-templates";
    }

    private MvcTestResult create(String name, String body) {
        return post(templatesPath(), Map.of("name", name, "body", body), agent);
    }

    private String submit(String summary) {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
