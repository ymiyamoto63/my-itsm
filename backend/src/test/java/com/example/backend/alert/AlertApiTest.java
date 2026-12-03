package com.example.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class AlertApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();
    private static final String ADMIN_EMAIL = "alert.admin@example.com";

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor customer;
    private String agentEmail = "";
    private String agentId = "";
    private String projectKey = "";
    private String url = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        admin = signedIn(ADMIN_EMAIL, "アラート 管理者", "ADMIN");
        agentEmail = "alert" + run + ".agent@example.com";
        agent = signedIn(agentEmail, "アラート 担当者", "AGENT");
        customer = signedIn("alert.customer@example.com", "アラート 顧客", "CUSTOMER");
        agentId = idOf(agentEmail);
        projectKey = "AL" + run;
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "監視", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult created = post(integrationsUri(), integration("Prometheus"), admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        url = read(created, "$.url");
    }

    @Test
    void anAlertGoesToWhoIsOnCallAndRepeatsAreCounted() {
        putOnCall(agentId);
        assertThat(url).startsWith(DEFAULT_TENANT_URL + "api/alert-intake/");

        MvcTestResult first = send(alert("ディスクの空きが 5% 未満", "db-01 の /var", "disk-db-01", "P1"));
        MvcTestResult again = send(alert("ディスクの空きが 5% 未満", "", "disk-db-01", "P1"));

        assertThat(first).hasStatus(HttpStatus.CREATED);
        assertThat(read(first, "$.outcome")).isEqualTo("CREATED");
        assertThat(again).hasStatusOk();
        assertThat(read(again, "$.outcome")).isEqualTo("DEDUPLICATED");
        assertThat(read(again, "$.alert")).isEqualTo(read(first, "$.alert"));
        MvcTestResult open = get(alertsUri(), agent);
        assertThat(readAll(open, "$[*].summary")).containsExactly("ディスクの空きが 5% 未満");
        assertThat(JsonPath.<Integer>read(body(open), "$[0].occurrences")).isEqualTo(2);
        assertThat(read(open, "$[0].priority")).isEqualTo("HIGHEST");
        assertThat(read(open, "$[0].details")).isEqualTo("db-01 の /var");
        assertThat(read(open, "$[0].responder.displayName")).isEqualTo("アラート 担当者");
        assertThat(Instant.parse(read(open, "$[0].lastOccurredAt")))
                .isAfterOrEqualTo(Instant.parse(read(open, "$[0].createdAt")));
        List<ReceivedMail> received = mailpit.receivedBy(agentEmail);
        assertThat(received).hasSize(1);
        assertThat(received.getFirst().subject()).isEqualTo("[" + projectKey + "] アラート (優先度 最高): ディスクの空きが 5% 未満");
        assertThat(received.getFirst().text())
                .contains("いまの当番はあなたです", "db-01 の /var", DEFAULT_TENANT_URL + "alerts/" + read(first, "$.alert"));
        assertThat(readAll(get(integrationsUri(), admin), "$[*].lastReceivedAt"))
                .doesNotContainNull();
    }

    @Test
    void withNobodyActiveOnCallTheAdminsAreTold() {
        putOnCall(agentId);
        jdbc.sql("UPDATE users SET deactivated_at = now() WHERE email = :email")
                .param("email", agentEmail)
                .update();

        String summary = "API の応答が遅い " + UUID.randomUUID();
        String id = read(send(alert(summary, null, null, null)), "$.alert");

        MvcTestResult alert = get("/api/alerts/" + id, admin);
        assertThat(JsonPath.<Object>read(body(alert), "$.responder")).isNull();
        assertThat(read(alert, "$.priority")).isEqualTo("MEDIUM");
        assertThat(mailpit.receivedBy(agentEmail)).isEmpty();
        assertThat(mailpit.receivedBy(ADMIN_EMAIL))
                .anySatisfy(mail -> assertThat(mail.text()).contains(summary, "当番が決まっていない"));
    }

    @Test
    void staffAcknowledgeCloseAndOpenAnIncidentFromAnAlert() {
        String typeId = read(
                post(
                        "/api/projects/" + projectKey + "/request-types",
                        Map.of(
                                "name",
                                "障害",
                                "description",
                                "",
                                "workCategory",
                                "INCIDENT",
                                "fields",
                                List.of(Map.of(
                                        "label",
                                        "影響の範囲",
                                        "kind",
                                        "SHORT_TEXT",
                                        "required",
                                        true,
                                        "options",
                                        List.of()))),
                        admin),
                "$.id");
        askForApprovalOnArrival(projectKey, List.of(ADMIN_EMAIL), admin);
        String id = read(send(alert("決済が失敗する", "エラー率 30%", "payments", "high")), "$.alert");
        String alertUri = "/api/alerts/" + id;

        MvcTestResult acknowledged = post(alertUri + "/acknowledge", Map.of(), agent);
        assertThat(acknowledged).hasStatusOk();
        assertThat(read(acknowledged, "$.status")).isEqualTo("ACKNOWLEDGED");
        assertThat(read(acknowledged, "$.acknowledgedBy.displayName")).isEqualTo("アラート 担当者");
        assertThat(read(acknowledged, "$.acknowledgedAt")).isNotNull();
        assertThat(post(alertUri + "/acknowledge", Map.of(), agent)).hasStatus(HttpStatus.CONFLICT);
        assertThat(readAll(get(alertsUri() + "?status=ACKNOWLEDGED", agent), "$[*].id"))
                .containsExactly(id);
        assertThat(readAll(get(alertsUri(), agent), "$[*].id")).isEmpty();

        MvcTestResult linked = post(alertUri + "/request", Map.of("requestTypeId", typeId), agent);
        assertThat(linked).hasStatusOk();
        String requestKey = read(linked, "$.request");
        MvcTestResult request = get("/api/requests/" + requestKey, agent);
        assertThat(read(request, "$.summary")).isEqualTo("決済が失敗する");
        assertThat(read(request, "$.details")).isEqualTo("エラー率 30%");
        assertThat(read(request, "$.priority")).isEqualTo("HIGH");
        assertThat(readAll(get("/api/approvals", admin), "$[*].key")).contains(requestKey);
        assertThat(mailpit.receivedBy(agentEmail))
                .extracting(ReceivedMail::subject)
                .contains("[" + requestKey + "] 依頼を受け付けました: 決済が失敗する");
        assertThat(post(alertUri + "/request", Map.of("requestTypeId", typeId), agent))
                .hasStatus(HttpStatus.CONFLICT);

        MvcTestResult closed = post(alertUri + "/close", Map.of(), agent);
        assertThat(read(closed, "$.status")).isEqualTo("CLOSED");
        assertThat(read(closed, "$.closedBy.displayName")).isEqualTo("アラート 担当者");
        assertThat(read(closed, "$.closedAt")).isNotNull();
        assertThat(read(closed, "$.request")).isEqualTo(requestKey);
        assertThat(post(alertUri + "/close", Map.of(), agent)).hasStatus(HttpStatus.CONFLICT);
        MvcTestResult reopened = send(alert("決済が失敗する", null, "payments", null));
        assertThat(read(reopened, "$.outcome")).isEqualTo("CREATED");
        assertThat(read(reopened, "$.alert")).isNotEqualTo(id);
    }

    @Test
    void theMonitoringToolResolvesItsOwnAlert() {
        String id = read(send(alert("メモリ不足", null, "mem-01", "P2")), "$.alert");
        Map<String, Object> resolved = alert("メモリ不足", null, "mem-01", null);
        resolved.put("resolved", true);

        MvcTestResult closed = send(resolved);
        MvcTestResult repeated = send(resolved);

        assertThat(read(closed, "$.outcome")).isEqualTo("CLOSED");
        assertThat(read(closed, "$.alert")).isEqualTo(id);
        assertThat(read(repeated, "$.outcome")).isEqualTo("IGNORED");
        assertThat(JsonPath.<Object>read(body(repeated), "$.alert")).isNull();
        MvcTestResult alert = get("/api/alerts/" + id, agent);
        assertThat(read(alert, "$.status")).isEqualTo("CLOSED");
        assertThat(JsonPath.<Object>read(body(alert), "$.closedBy")).isNull();
        resolved.remove("key");
        assertThat(send(resolved)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send(alert("x", null, null, "P9"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send(alert(" ", null, null, null))).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void onlyStaffSeeAlertsAndOnlyAdminsManageIntegrations() {
        String id = read(send(alert("証明書の期限切れが近い", null, null, "LOW")), "$.alert");
        String integrationId = read(get(integrationsUri(), admin), "$[0].id");

        assertThat(get(alertsUri(), customer)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/alerts/" + id, customer)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/alerts/" + UUID.randomUUID(), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(integrationsUri(), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(integrationsUri(), integration("x"), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(integrationsUri() + "/" + integrationId, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete(integrationsUri() + "/" + integrationId, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(send(alert("届かない", null, null, null))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(read(get("/api/alerts/" + id, agent), "$.summary")).isEqualTo("証明書の期限切れが近い");
        MvcTestResult log = get("/api/audit-log?area=PROJECTS", admin);
        String mine = "$.entries[?(@.subject == '" + projectKey + "')]";
        assertThat(JsonPath.<List<String>>read(body(log), mine + ".action"))
                .containsExactly("ALERT_INTEGRATION_DELETED", "ALERT_INTEGRATION_CREATED", "PROJECT_CREATED");
    }

    @Test
    void anAgentCannotReachAlertsOfAProjectTheyDoNotHandle() {
        String id = read(send(alert("証明書の期限切れが近い", null, null, "LOW")), "$.alert");
        String typeId = read(
                post(
                        "/api/projects/" + projectKey + "/request-types",
                        Map.of("name", "障害", "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                        admin),
                "$.id");
        handOnlyTo(projectKey, List.of(), admin);

        assertThat(get("/api/alerts/" + id, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/alerts/" + id + "/acknowledge", Map.of(), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/alerts/" + id + "/close", Map.of(), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/alerts/" + id + "/request", Map.of("requestTypeId", typeId), agent))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/alerts/" + id, admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status")
                .isEqualTo("OPEN");
    }

    @Test
    void anUnknownProjectHasNoAlertsOrIntegrations() {
        assertThat(get("/api/projects/NONE/alerts", agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/projects/NONE/alert-integrations", admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aProjectHasAtMostTenIntegrations() {
        for (int i = 1; i < 10; i++) {
            assertThat(post(integrationsUri(), integration("監視 " + i), admin)).hasStatus(HttpStatus.CREATED);
        }

        assertThat(post(integrationsUri(), integration("多すぎる"), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(integrationsUri(), integration(" "), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get(integrationsUri(), admin), "$[*].id")).hasSize(10);
    }

    private void putOnCall(String userId) {
        assertThat(put(
                        "/api/projects/" + projectKey + "/on-call",
                        Map.of(
                                "firstHandoff",
                                "2020-01-01T09:00",
                                "shiftDays",
                                7,
                                "memberIds",
                                List.of(userId),
                                "overrides",
                                List.of()),
                        admin))
                .hasStatusOk();
    }

    private static Map<String, Object> alert(
            String summary, @Nullable String details, @Nullable String key, @Nullable String priority) {
        Map<String, Object> body = new HashMap<>();
        body.put("summary", summary);
        body.put("details", details);
        body.put("key", key);
        body.put("priority", priority);
        return body;
    }

    @Test
    void alertsGoToTheServiceAccountOfTheirIntegration() {
        String branchEmail = "alert" + projectKey.toLowerCase(java.util.Locale.ROOT) + ".branch@example.com";
        RequestPostProcessor branchAgent = signedIn(branchEmail, "拠点の当番", "AGENT");
        String branch = serviceAccountOnlyFor("アラートの拠点 " + projectKey, List.of(branchEmail), admin);
        putOnCall(agentId);
        MvcTestResult created = post(integrationsUri(), Map.of("name", "拠点の監視", "serviceAccountId", branch), admin);
        assertThat(read(created, "$.integration.serviceAccountId")).isEqualTo(branch);
        url = read(created, "$.url");

        MvcTestResult raised = send(alert("拠点のサーバーが止まった", "", "branch-01", "P2"));

        assertThat(raised).hasStatus(HttpStatus.CREATED);
        assertThat(readAll(get(alertsUri(), branchAgent), "$[*].summary")).containsExactly("拠点のサーバーが止まった");
        assertThat(readAll(get(alertsUri(), agent), "$[*].summary")).isEmpty();
        assertThat(read(get(alertsUri(), branchAgent), "$[0].responder")).isNull();
        assertThat(mailpit.receivedBy(agentEmail)).isEmpty();
        assertThat(post(integrationsUri(), Map.of("name", "どこにもない", "serviceAccountId", agentId), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult send(Map<String, Object> body) {
        return mvc.post()
                .uri(URI.create(url).getPath())
                .with(anonymous())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))
                .exchange();
    }

    private String alertsUri() {
        return "/api/projects/" + projectKey + "/alerts";
    }

    private Map<String, String> integration(String name) {
        return Map.of(
                "name",
                name,
                "serviceAccountId",
                defaultServiceAccount().value().toString());
    }

    private String integrationsUri() {
        return "/api/projects/" + projectKey + "/alert-integrations";
    }
}
