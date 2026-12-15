package com.example.backend.integration.intake;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class WebhookApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();
    private static final String ADMIN_EMAIL = "hook.admin@example.com";

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private String agentEmail = "";
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        admin = signedIn(ADMIN_EMAIL, "管理者", "ADMIN");
        agentEmail = "hook" + run + ".agent@example.com";
        agent = signedIn(agentEmail, "担当者", "AGENT");
        itServiceKey = "W" + run + "H";
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "監視", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = createType(itServiceKey, "障害の通知");
    }

    @Test
    @Requirement(id = "R69-0-252", value = "依頼用 Webhook の URL に件名と詳細を送ると、送るたびに新しい依頼が作られ、ほかの依頼と同じく受付の通知と承認の依頼が届く")
    void anOutsideToolOpensARequestThroughTheWebhook() {
        MvcTestResult created = createWebhook(itServiceKey, "監視ツール", typeId);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String url = read(created, "$.url");
        assertThat(url).startsWith(SITE_URL + "api/webhooks/");
        assertThat(read(created, "$.webhook.lastReceivedAt")).isNull();

        MvcTestResult received = send(url, submission("ディスクの空きが 5% 未満", "db-01 の /var"));

        assertThat(received).hasStatus(HttpStatus.CREATED);
        String key = read(received, "$.request");
        assertThat(key).startsWith(itServiceKey + "-");
        MvcTestResult request = get("/api/requests/" + key, agent);
        assertThat(read(request, "$.summary")).isEqualTo("ディスクの空きが 5% 未満");
        assertThat(read(request, "$.details")).isEqualTo("db-01 の /var");
        assertThat(read(request, "$.requestTypeName")).isEqualTo("障害の通知");
        assertThat(read(request, "$.reporter.displayName")).isEqualTo("管理者");
        assertThat(readAll(get(webhooksUri(itServiceKey), admin), "$[*].lastReceivedAt"))
                .doesNotContainNull();
    }

    @Test
    @Requirement(id = "R69-0-252")
    void anOutsideToolMaySendFieldsThatTheWebhookDoesNotUse() {
        String url = read(createWebhook(itServiceKey, "監視ツール", typeId), "$.url");
        Map<String, Object> body = submission("余分な項目つき", "");
        body.put("host", "db-01");

        assertThat(send(url, body)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-252")
    void everySubmissionOpensANewRequest() {
        String url = read(createWebhook(itServiceKey, "監視ツール", typeId), "$.url");

        MvcTestResult first = send(url, submission("CPU 高負荷", ""));
        MvcTestResult second = send(url, submission("CPU 高負荷", ""));

        assertThat(first).hasStatus(HttpStatus.CREATED);
        assertThat(second).hasStatus(HttpStatus.CREATED);
        assertThat(read(second, "$.request")).isNotEqualTo(read(first, "$.request"));
    }

    @Test
    @Requirement(id = "R69-0-252")
    void aWebhookRequestNotifiesItsReporterAndAsksForApprovalLikeAnyOther() {
        askForApprovalOnArrival(itServiceKey, List.of(agentEmail), admin);
        String url = read(createWebhook(itServiceKey, "監視ツール", typeId), "$.url");

        String key = read(send(url, submission("承認の要る通知", "")), "$.request");

        assertThat(readAll(get("/api/approvals", agent), "$[*].key")).containsExactly(key);
        assertThat(mailpit.receivedBy(ADMIN_EMAIL))
                .extracting(ReceivedMail::subject)
                .contains("[" + key + "] 依頼を受け付けました: 承認の要る通知");
    }

    @Test
    @Requirement(id = "R69-0-253", value = "知らないか消した依頼用 Webhook の URL への送信は見つからないとして断り、件名が空か 255 文字を超える送信も断る")
    void anUnknownOrDeletedWebhookIsNotFoundAndAnAlertMustBeValid() {
        MvcTestResult created = createWebhook(itServiceKey, "監視ツール", typeId);
        String url = read(created, "$.url");
        String id = read(created, "$.webhook.id");

        assertThat(send(url, submission("", ""))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send(url, submission("x".repeat(256), ""))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send(url + "x", submission("知らない", ""))).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(delete(webhooksUri(itServiceKey) + "/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(send(url, submission("消した後", ""))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(webhooksUri(itServiceKey) + "/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(webhooksUri(itServiceKey), admin), "$[*].id")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-386", value = "依頼用 Webhook を作り、消せるのは、そのサービスの主管部の責任者と管理者だけで、1 つのサービスに 10 個まで")
    void onlyAdminsAndLeadsManageWebhooksWithinTheirItService() {
        String otherItService = itServiceKey + "X";
        assertThat(post("/api/services", Map.of("key", otherItService, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String foreignType = createType(otherItService, "別の種類");
        String id = read(createWebhook(itServiceKey, "監視ツール", typeId), "$.webhook.id");

        assertThat(get(webhooksUri(itServiceKey), agent)).hasStatusOk();
        assertThat(post(webhooksUri(itServiceKey), Map.of("name", "x", "requestTypeId", typeId), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(createWebhook(itServiceKey, "別の種類へ", foreignType)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(createWebhook(itServiceKey, " ", typeId)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(delete(webhooksUri(otherItService) + "/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(webhooksUri(itServiceKey), admin), "$[*].name")).containsExactly("監視ツール");
        assertThat(get(webhooksUri("NOPE"), admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-386")
    void aItServiceHasAtMostTenWebhooks() {
        for (int i = 0; i < 10; i++) {
            assertThat(createWebhook(itServiceKey, "監視 " + i, typeId)).hasStatus(HttpStatus.CREATED);
        }

        assertThat(createWebhook(itServiceKey, "11 個目", typeId)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-387", value = "依頼用 Webhook とメールの受付が使うリクエストタイプは消せない")
    void theRequestTypeForAWebhookCannotBeDeleted() {
        createWebhook(itServiceKey, "監視ツール", typeId);
        String types = "/api/services/" + itServiceKey + "/request-types/";

        assertThat(mvc.delete().uri(types + typeId).with(admin).with(csrf())).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    @Requirement(id = "R69-0-279")
    void creatingAndDeletingAWebhookIsAudited() {
        String id = read(createWebhook(itServiceKey, "監視ツール", typeId), "$.webhook.id");
        delete(webhooksUri(itServiceKey) + "/" + id, admin);

        MvcTestResult log = get("/api/audit-log?area=SERVICES", admin);
        assertThat(readAll(log, "$.entries[?(@.subject == '" + itServiceKey + "')].action"))
                .startsWith("WEBHOOK_DELETED", "WEBHOOK_CREATED");
        assertThat(readAll(
                        log,
                        "$.entries[?(@.action == 'WEBHOOK_CREATED' && @.subject == '" + itServiceKey
                                + "')].changes[*].after"))
                .containsExactly("監視ツール", "障害の通知");
    }

    private MvcTestResult createWebhook(String itService, String name, String requestType) {
        return post(webhooksUri(itService), Map.of("name", name, "requestTypeId", requestType), admin);
    }

    private static Map<String, Object> submission(String summary, String details) {
        Map<String, Object> body = new HashMap<>();
        body.put("summary", summary);
        body.put("details", details);
        return body;
    }

    private MvcTestResult send(String url, Map<String, Object> body) {
        return mvc.post()
                .uri(URI.create(url).getPath())
                .with(anonymous())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))
                .exchange();
    }

    private String createType(String itService, String name) {
        return read(
                post(
                        "/api/services/" + itService + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                        admin),
                "$.id");
    }

    private static String webhooksUri(String itService) {
        return "/api/services/" + itService + "/webhooks";
    }
}
