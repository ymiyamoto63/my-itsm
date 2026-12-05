package com.example.backend.servicedesk.triage;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class TriageApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String supportDeskKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("triage.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("triage.agent@example.com", "担当 花子", "AGENT");
        alice = signedIn("triage.alice@example.com", "アリス", "CUSTOMER");
        supportDeskKey = "IU" + RUNS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "優先度", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/request-types",
                        Map.of("name", "障害", "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    void anAssessmentSetsThePriorityFromTheMatrix() {
        String key = submit("メールが届かない");
        assertThat(get(path(key), agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("{\"impact\": null, \"urgency\": null, \"priority\": null}");

        assertThat(assess(key, "HIGH", "MEDIUM", agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(
                        json.writeValueAsString(Map.of("impact", "HIGH", "urgency", "MEDIUM", "priority", "HIGH")));
        assertThat(get("/api/requests/" + key, agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.priority")
                .isEqualTo("HIGH");

        assertThat(assess(key, "LOW", "LOW", agent)).hasStatusOk();
        assertThat(get(path(key), agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(
                        json.writeValueAsString(Map.of("impact", "LOW", "urgency", "LOW", "priority", "LOWEST")));
        assertThat(get("/api/requests/" + key, agent))
                .bodyJson()
                .extractingPath("$.priority")
                .isEqualTo("LOWEST");
        assertThat(get("/api/requests/" + key + "/activity", agent))
                .bodyJson()
                .extractingPath("$[*].change.to")
                .asArray()
                .contains("HIGH", "LOWEST");
    }

    @Test
    void reassessingWithTheSameValuesKeepsAManualPriorityChangeAside() {
        String key = submit("VPN が遅い");
        assertThat(assess(key, "MEDIUM", "MEDIUM", agent)).hasStatusOk();
        assertThat(put("/api/requests/" + key + "/priority", Map.of("priority", "HIGHEST"), agent))
                .hasStatusOk();
        assertThat(get("/api/requests/" + key, agent))
                .bodyJson()
                .extractingPath("$.priority")
                .isEqualTo("HIGHEST");
        assertThat(get(path(key), agent))
                .bodyJson()
                .isLenientlyEqualTo(
                        json.writeValueAsString(Map.of("impact", "MEDIUM", "urgency", "MEDIUM", "priority", "MEDIUM")));
    }

    @Test
    void onlyStaffAssessVisibleRequests() {
        String key = submit("プリンターが動かない");
        assertThat(get(path(key), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(assess(key, "HIGH", "HIGH", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(path(supportDeskKey + "-999"), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(assess(supportDeskKey + "-999", "HIGH", "HIGH", agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(path(key), Map.of("impact", "HIGH"), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(path(key), Map.of("impact", "HUGE", "urgency", "LOW"), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(path(key), agent))
                .bodyJson()
                .isLenientlyEqualTo("{\"impact\": null, \"urgency\": null, \"priority\": null}");
    }

    private String path(String key) {
        return "/api/requests/" + key + "/assessment";
    }

    private MvcTestResult assess(String key, String impact, String urgency, RequestPostProcessor who) {
        return put(path(key), Map.of("impact", impact, "urgency", urgency), who);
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
