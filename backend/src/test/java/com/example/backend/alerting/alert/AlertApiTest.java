package com.example.backend.alerting.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.SecretToken;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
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
    private String itServiceKey = "";
    private String url = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        admin = signedIn(ADMIN_EMAIL, "アラート 管理者", "ADMIN");
        agentEmail = "alert" + run + ".agent@example.com";
        agent = signedIn(agentEmail, "アラート 担当者", "AGENT");
        customer = signedIn("alert.customer@example.com", "アラート 顧客", "CUSTOMER");
        agentId = idOf(agentEmail);
        itServiceKey = "AL" + run;
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "監視", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult created = post(integrationsUri(), integration("Prometheus"), admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        url = read(created, "$.url");
    }

    @Test
    void aMonitoringToolMaySendFieldsThatTheIntakeDoesNotUse() {
        putOnCall(agentId);
        Map<String, Object> body = alert("余分な項目つき", null, null, null);
        body.put("tags", List.of("db"));

        assertThat(send(body)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(
            id = "R69-0-269",
            value = "アラートの受け口に届いたアラートは、いまの当番に (当番がいないか止められていれば管理者全員に) メールで知らせ、同じキーで届いたものは 1 件にまとめて回数を数える")
    void anAlertGoesToWhoIsOnCallAndRepeatsAreCounted() {
        putOnCall(agentId);
        assertThat(url).startsWith(SITE_URL + "api/alert-intake/");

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
        assertThat(received.getFirst().subject()).isEqualTo("[" + itServiceKey + "] アラート (優先度 最高): ディスクの空きが 5% 未満");
        assertThat(received.getFirst().text())
                .contains("いまの当番はあなたです", "db-01 の /var", SITE_URL + "alerts/" + read(first, "$.alert"));
        assertThat(readAll(get(integrationsUri(), admin), "$[*].lastReceivedAt"))
                .doesNotContainNull();
    }

    @Test
    @Requirement(id = "R67-2-3", value = "1 つのアラートの受け口が受け取るアラートは 1 時間に 1200 件までで、超えると 429 を返す")
    void oneIntegrationTakesTwelveHundredAlertsAnHour() {
        String first = url;
        jdbc.sql("""
                        INSERT INTO limited_attempts (kind, account, client_address, attempted_at)
                        SELECT 'ALERT_INTAKE', :account, '192.0.2.' || (n % 250), :now
                        FROM generate_series(1, 1200) AS n
                        """)
                .param("account", new SecretToken(first.substring(first.lastIndexOf('/') + 1)).hash())
                .param("now", OffsetDateTime.now(time))
                .update();

        assertThat(send(alert("多すぎるアラート", null, null, null))).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        url = read(post(integrationsUri(), integration("Zabbix"), admin), "$.url");
        assertThat(send(alert("別の受け口のアラート", null, null, null))).hasStatus(HttpStatus.CREATED);

        time.advance(Duration.ofHours(1));
        url = first;

        assertThat(send(alert("時間が経ったあとのアラート", null, null, null))).hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-269")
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
    @Requirement(
            id = "R69-0-270",
            value = "スタッフはアラートを確認し、解決し、アラートから同じ件名の依頼を 1 件だけ作れ、依頼の優先度は監視ツールの P1〜P5 を最高〜最低にしたもの (無ければ中) になる")
    void staffAcknowledgeCloseAndOpenAnIncidentFromAnAlert() {
        String typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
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
        askForApprovalOnArrival(itServiceKey, List.of(ADMIN_EMAIL), admin);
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
    @Requirement(id = "R69-0-271", value = "監視ツールは同じキーで解消を送ってアラートを解決でき、キーの無い解消は受け付けない")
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
    @Requirement(id = "R69-0-272", value = "アラートはスタッフだけが見られ、アラートの受け口はサービスの主管部の責任者と管理者だけが、1 つのサービスに 10 件まで作り、消せる")
    void onlyStaffSeeAlertsAndOnlyAdminsAndLeadsManageIntegrations() {
        String id = read(send(alert("証明書の期限切れが近い", null, null, "LOW")), "$.alert");
        String integrationId = read(get(integrationsUri(), admin), "$[0].id");

        assertThat(get(alertsUri(), customer)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/alerts/" + id, customer)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/alerts/" + UUID.randomUUID(), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(integrationsUri(), agent)).hasStatusOk();
        assertThat(post(integrationsUri(), integration("x"), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(integrationsUri() + "/" + integrationId, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete(integrationsUri() + "/" + integrationId, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(send(alert("届かない", null, null, null))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(read(get("/api/alerts/" + id, agent), "$.summary")).isEqualTo("証明書の期限切れが近い");
        MvcTestResult log = get("/api/audit-log?area=SERVICES", admin);
        String mine = "$.entries[?(@.subject == '" + itServiceKey + "')]";
        assertThat(JsonPath.<List<String>>read(body(log), mine + ".action"))
                .containsExactly("ALERT_INTEGRATION_DELETED", "ALERT_INTEGRATION_CREATED", "SERVICE_CREATED");
    }

    @Test
    void anAgentCannotReachAlertsOfAItServiceTheyDoNotHandle() {
        String id = read(send(alert("証明書の期限切れが近い", null, null, "LOW")), "$.alert");
        String typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "障害", "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                        admin),
                "$.id");
        handOnlyTo(itServiceKey, List.of(), admin);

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
    void anUnknownItServiceHasNoAlertsOrIntegrations() {
        assertThat(get("/api/services/NONE/alerts", agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/services/NONE/alert-integrations", admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-272")
    void aItServiceHasAtMostTenIntegrations() {
        for (int i = 1; i < 10; i++) {
            assertThat(post(integrationsUri(), integration("監視 " + i), admin)).hasStatus(HttpStatus.CREATED);
        }

        assertThat(post(integrationsUri(), integration("多すぎる"), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(integrationsUri(), integration(" "), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get(integrationsUri(), admin), "$[*].id")).hasSize(10);
    }

    private void putOnCall(String userId) {
        assertThat(put(
                        departmentPathOf(itServiceKey) + "/on-call",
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

    private MvcTestResult send(Map<String, Object> body) {
        return mvc.post()
                .uri(URI.create(url).getPath())
                .with(anonymous())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))
                .exchange();
    }

    private String alertsUri() {
        return "/api/services/" + itServiceKey + "/alerts";
    }

    private Map<String, String> integration(String name) {
        return Map.of("name", name);
    }

    private String integrationsUri() {
        return "/api/services/" + itServiceKey + "/alert-integrations";
    }
}
