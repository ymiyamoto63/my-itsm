package com.example.backend.integration.intake;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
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
    private String supportDeskKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        admin = signedIn(ADMIN_EMAIL, "管理者", "ADMIN");
        agentEmail = "hook" + run + ".agent@example.com";
        agent = signedIn(agentEmail, "担当者", "AGENT");
        supportDeskKey = "W" + run + "H";
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "監視", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = createType(supportDeskKey, "障害の通知");
    }

    @Test
    void anOutsideToolOpensARequestThroughTheWebhook() {
        MvcTestResult created = createWebhook(supportDeskKey, "監視ツール", typeId);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String url = read(created, "$.url");
        assertThat(url).startsWith(SITE_URL + "api/webhooks/");
        assertThat(read(created, "$.webhook.lastReceivedAt")).isNull();

        MvcTestResult received = send(url, alert("ディスクの空きが 5% 未満", "db-01 の /var", null));

        assertThat(received).hasStatus(HttpStatus.CREATED);
        assertThat(read(received, "$.outcome")).isEqualTo("CREATED");
        String key = read(received, "$.request");
        assertThat(key).startsWith(supportDeskKey + "-");
        MvcTestResult request = get("/api/requests/" + key, agent);
        assertThat(read(request, "$.summary")).isEqualTo("ディスクの空きが 5% 未満");
        assertThat(read(request, "$.details")).isEqualTo("db-01 の /var");
        assertThat(read(request, "$.requestTypeName")).isEqualTo("障害の通知");
        assertThat(read(request, "$.reporter.displayName")).isEqualTo("管理者");
        assertThat(readAll(get(webhooksUri(supportDeskKey), admin), "$[*].lastReceivedAt"))
                .doesNotContainNull();
    }

    @Test
    void theSameAlertIsAddedToItsOpenRequestUntilTheRequestIsResolved() {
        String url = read(createWebhook(supportDeskKey, "監視ツール", typeId), "$.url");
        String key = read(send(url, alert("CPU 高負荷", "", "cpu-web-01")), "$.request");

        MvcTestResult again = send(url, alert("CPU 高負荷", "まだ 95%", "cpu-web-01"));
        MvcTestResult other = send(url, alert("CPU 高負荷", "", "cpu-web-02"));

        assertThat(again).hasStatusOk();
        assertThat(read(again, "$.outcome")).isEqualTo("COMMENTED");
        assertThat(read(again, "$.request")).isEqualTo(key);
        assertThat(read(other, "$.outcome")).isEqualTo("CREATED");
        assertThat(read(other, "$.request")).isNotEqualTo(key);
        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", agent),
                        "$[?(@.change.type == 'COMMENTED')].change.body"))
                .containsExactly("CPU 高負荷\n\nまだ 95%");

        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();
        MvcTestResult afterResolved = send(url, alert("CPU 高負荷", "", "cpu-web-01"));
        String reopenedKey = read(afterResolved, "$.request");
        assertThat(read(afterResolved, "$.outcome")).isEqualTo("CREATED");
        assertThat(reopenedKey).isNotEqualTo(key);
        assertThat(read(send(url, alert("CPU 高負荷", "", "cpu-web-01")), "$.request"))
                .isEqualTo(reopenedKey);
    }

    @Test
    void aWebhookRequestNotifiesItsReporterAndAsksForApprovalLikeAnyOther() {
        askForApprovalOnArrival(supportDeskKey, List.of(agentEmail), admin);
        String url = read(createWebhook(supportDeskKey, "監視ツール", typeId), "$.url");

        String key = read(send(url, alert("承認の要る通知", "", null)), "$.request");

        assertThat(readAll(get("/api/approvals", agent), "$[*].key")).containsExactly(key);
        assertThat(mailpit.receivedBy(ADMIN_EMAIL))
                .extracting(ReceivedMail::subject)
                .contains("[" + key + "] 依頼を受け付けました: 承認の要る通知");
    }

    @Test
    void aRepeatedAlertMovesItsRequestUpTheQueue() {
        String url = read(createWebhook(supportDeskKey, "監視ツール", typeId), "$.url");
        String key = read(send(url, alert("繰り返す通知", "", "repeat")), "$.request");
        String updatedBefore = read(get("/api/requests/" + key, agent), "$.updatedAt");

        send(url, alert("繰り返す通知", "", "repeat"));

        assertThat(read(get("/api/requests/" + key, agent), "$.updatedAt")).isNotEqualTo(updatedBefore);
    }

    @Test
    void alertsWithoutAKeyAlwaysOpenANewRequest() {
        String url = read(createWebhook(supportDeskKey, "監視ツール", typeId), "$.url");

        String first = read(send(url, alert("通知", "", null)), "$.request");
        String blank = read(send(url, alert("通知", "", " ")), "$.request");
        String second = read(send(url, alert("通知", "", " ")), "$.request");

        assertThat(List.of(first, blank, second)).doesNotHaveDuplicates();
    }

    @Test
    void keysAreKeptApartBetweenWebhooks() {
        String first = read(createWebhook(supportDeskKey, "監視 A", typeId), "$.url");
        String second = read(createWebhook(supportDeskKey, "監視 B", typeId), "$.url");

        String fromFirst = read(send(first, alert("停止", "", "same")), "$.request");
        MvcTestResult fromSecond = send(second, alert("停止", "", "same"));

        assertThat(read(fromSecond, "$.outcome")).isEqualTo("CREATED");
        assertThat(read(fromSecond, "$.request")).isNotEqualTo(fromFirst);
    }

    @Test
    void anUnknownOrDeletedWebhookIsNotFoundAndAnAlertMustBeValid() {
        MvcTestResult created = createWebhook(supportDeskKey, "監視ツール", typeId);
        String url = read(created, "$.url");
        String id = read(created, "$.webhook.id");

        assertThat(send(url, alert("", "", null))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send(url, alert("x".repeat(256), "", null))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send(url, alert("長いキー", "", "k".repeat(256)))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send(url + "x", alert("知らない", "", null))).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(delete(webhooksUri(supportDeskKey) + "/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(send(url, alert("消した後", "", null))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(webhooksUri(supportDeskKey) + "/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(webhooksUri(supportDeskKey), admin), "$[*].id")).isEmpty();
    }

    @Test
    void onlyAdminsManageWebhooksWithinTheirSupportDesk() {
        String otherSupportDesk = supportDeskKey + "X";
        assertThat(post("/api/support-desks", Map.of("key", otherSupportDesk, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String foreignType = createType(otherSupportDesk, "別の種類");
        String id = read(createWebhook(supportDeskKey, "監視ツール", typeId), "$.webhook.id");

        assertThat(get(webhooksUri(supportDeskKey), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(webhooksUri(supportDeskKey), Map.of("name", "x", "requestTypeId", typeId), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(createWebhook(supportDeskKey, "別の種類へ", foreignType)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(createWebhook(supportDeskKey, " ", typeId)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(delete(webhooksUri(otherSupportDesk) + "/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(webhooksUri(supportDeskKey), admin), "$[*].name"))
                .containsExactly("監視ツール");
        assertThat(get(webhooksUri("NOPE"), admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aSupportDeskHasAtMostTenWebhooks() {
        for (int i = 0; i < 10; i++) {
            assertThat(createWebhook(supportDeskKey, "監視 " + i, typeId)).hasStatus(HttpStatus.CREATED);
        }

        assertThat(createWebhook(supportDeskKey, "11 個目", typeId)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void theRequestTypeForAWebhookCannotBeDeleted() {
        createWebhook(supportDeskKey, "監視ツール", typeId);
        String types = "/api/support-desks/" + supportDeskKey + "/request-types/";

        assertThat(mvc.delete().uri(types + typeId).with(admin).with(csrf())).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void creatingAndDeletingAWebhookIsAudited() {
        String id = read(createWebhook(supportDeskKey, "監視ツール", typeId), "$.webhook.id");
        delete(webhooksUri(supportDeskKey) + "/" + id, admin);

        MvcTestResult log = get("/api/audit-log?area=SUPPORT_DESKS", admin);
        assertThat(readAll(log, "$.entries[?(@.subject == '" + supportDeskKey + "')].action"))
                .startsWith("WEBHOOK_DELETED", "WEBHOOK_CREATED");
        assertThat(readAll(
                        log,
                        "$.entries[?(@.action == 'WEBHOOK_CREATED' && @.subject == '" + supportDeskKey
                                + "')].changes[*].after"))
                .containsExactly("監視ツール", "障害の通知");
    }

    private MvcTestResult createWebhook(String supportDesk, String name, String requestType) {
        return post(webhooksUri(supportDesk), Map.of("name", name, "requestTypeId", requestType), admin);
    }

    private static Map<String, Object> alert(String summary, String details, @Nullable String key) {
        Map<String, Object> body = new HashMap<>();
        body.put("summary", summary);
        body.put("details", details);
        body.put("key", key);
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

    private String createType(String supportDesk, String name) {
        return read(
                post(
                        "/api/support-desks/" + supportDesk + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                        admin),
                "$.id");
    }

    private static String webhooksUri(String supportDesk) {
        return "/api/support-desks/" + supportDesk + "/webhooks";
    }
}
