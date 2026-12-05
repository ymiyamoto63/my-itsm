package com.example.backend.servicedesk.slametric;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class CustomSlaApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String supportDeskKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("customsla.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("customsla.agent@example.com", "担当者", "AGENT");
        alice = signedIn("customsla.alice@example.com", "アリス", "CUSTOMER");
        supportDeskKey = "SM" + RUNS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "指標", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    void anAdminDefinesMetricsAndAgentsSeeTheirClocksOnARequest() {
        Map<String, Object> untilWork = metric(
                " 作業開始まで ",
                "REQUEST_CREATED",
                "WORK_STARTED",
                List.of(),
                List.of(goal("MEDIUM", 60), goal("HIGH", 30)));
        Map<String, Object> working = metric(
                "作業時間", "WORK_STARTED", "RESOLVED", List.of("WAITING_FOR_CUSTOMER"), List.of(goal("MEDIUM", 480)));
        String expected = """
                {"metrics": [
                  {"name": "作業開始まで", "startsOn": "REQUEST_CREATED", "stopsOn": "WORK_STARTED", "pausedIn": [],
                   "goals": [{"priority": "HIGH", "targetMinutes": 30}, {"priority": "MEDIUM", "targetMinutes": 60}]},
                  {"name": "作業時間", "startsOn": "WORK_STARTED", "stopsOn": "RESOLVED",
                   "pausedIn": ["WAITING_FOR_CUSTOMER"], "goals": [{"priority": "MEDIUM", "targetMinutes": 480}]}]}
                """;

        assertThat(put(metricsPath(), Map.of("metrics", List.of(untilWork, working)), admin))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo(expected);
        assertThat(get(metricsPath(), admin)).bodyJson().isStrictlyEqualTo(expected);

        String key = submit();
        assertThat(get("/api/requests/" + key + "/custom-sla", agent))
                .bodyJson()
                .isLenientlyEqualTo("""
                [{"metric": "作業開始まで", "phase": "RUNNING", "goalMinutes": 60}]""");
        assertThat(transition(key, "IN_PROGRESS", agent)).hasStatusOk();
        assertThat(get("/api/requests/" + key + "/custom-sla", agent))
                .bodyJson()
                .isLenientlyEqualTo("""
                [{"metric": "作業開始まで", "phase": "STOPPED", "goalMinutes": 60},
                 {"metric": "作業時間", "phase": "RUNNING", "goalMinutes": 480}]""");

        MvcTestResult log = get("/api/audit-log?area=SUPPORT_DESKS", admin);
        assertThat(readAll(
                        log,
                        "$.entries[?(@.subject == '" + supportDeskKey + "' && @.action == 'SLA_METRICS_CHANGED')]"
                                + ".changes[0].after"))
                .containsExactly("作業開始まで（開始: 依頼の作成、停止: 作業の開始、一時停止: なし、目標: HIGH 30 分 / MEDIUM 60 分）、"
                        + "作業時間（開始: 作業の開始、停止: 解決、一時停止: お客様の返信待ち、目標: MEDIUM 480 分）");
        assertThat(put(metricsPath(), Map.of("metrics", List.of(untilWork, working)), admin))
                .hasStatusOk();
        assertThat(readAll(
                        get("/api/audit-log?area=SUPPORT_DESKS", admin),
                        "$.entries[?(@.subject == '" + supportDeskKey + "' && @.action == 'SLA_METRICS_CHANGED')]"))
                .hasSize(1);
    }

    @Test
    void metricsMustBeFewUniqueAndSensible() {
        Map<String, Object> valid = metric("指標", "REQUEST_CREATED", "RESOLVED", List.of(), List.of(goal("LOW", 60)));
        assertThat(put(metricsPath(), Map.of("metrics", List.of(valid, valid)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        metricsPath(),
                        Map.of(
                                "metrics",
                                IntStream.range(0, 6)
                                        .mapToObj(i ->
                                                metric("指標" + i, "REQUEST_CREATED", "RESOLVED", List.of(), List.of()))
                                        .toList()),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        metricsPath(),
                        Map.of(
                                "metrics",
                                IntStream.range(0, 5)
                                        .mapToObj(i ->
                                                metric("指標" + i, "REQUEST_CREATED", "RESOLVED", List.of(), List.of()))
                                        .toList()),
                        admin))
                .hasStatusOk();
        assertThat(put(
                        metricsPath(),
                        Map.of(
                                "metrics",
                                List.of(metric(
                                        "指標",
                                        "REQUEST_CREATED",
                                        "RESOLVED",
                                        List.of(),
                                        List.of(goal("LOW", 60), goal("LOW", 90))))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        metricsPath(),
                        Map.of("metrics", List.of(metric("指標", "WORK_STARTED", "WORK_STARTED", List.of(), List.of()))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        metricsPath(),
                        Map.of("metrics", List.of(metric("指標", "SOMETIME", "RESOLVED", List.of(), List.of()))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get(metricsPath(), admin), "$.metrics[*].name")).hasSize(5);
    }

    @Test
    void onlyAdminsDefineMetricsAndOnlyStaffSeeClocks() {
        String key = submit();
        assertThat(get(metricsPath(), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(metricsPath(), Map.of("metrics", List.of()), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/support-desks/NOPE/sla-metrics", admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/requests/" + key + "/custom-sla", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/requests/" + supportDeskKey + "-9999/custom-sla", agent))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/requests/" + key + "/custom-sla", agent))
                .bodyJson()
                .isStrictlyEqualTo("[]");
    }

    private String metricsPath() {
        return "/api/support-desks/" + supportDeskKey + "/sla-metrics";
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/support-desks/" + supportDeskKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "相談", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private static Map<String, Object> metric(
            String name, String startsOn, String stopsOn, List<String> pausedIn, List<Map<String, Object>> goals) {
        return Map.of("name", name, "startsOn", startsOn, "stopsOn", stopsOn, "pausedIn", pausedIn, "goals", goals);
    }

    private static Map<String, Object> goal(String priority, int minutes) {
        return Map.of("priority", priority, "targetMinutes", minutes);
    }
}
