package com.example.backend.servicedesk.sla;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.jayway.jsonpath.JsonPath;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class SlaMetricApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("customsla.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("customsla.agent@example.com", "担当者", "AGENT");
        alice = signedIn("customsla.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = "SM" + RUNS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "指標", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-102", value = "新しいサービスは、優先度ごとの目標を持つ「初回応答」と「解決」の SLA の指標で、受け付けからの営業時間を測る")
    void aNewServiceMeasuresTheFirstResponseAndTheResolution() {
        assertThat(get(metricsPath(), admin)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"metrics": [
                  {"name": "初回応答", "startsOn": "REQUEST_CREATED", "stopsOn": "FIRST_REPLY", "pausedIn": [],
                   "goals": [{"priority": "HIGHEST", "targetMinutes": 30}, {"priority": "HIGH", "targetMinutes": 60},
                             {"priority": "MEDIUM", "targetMinutes": 240}, {"priority": "LOW", "targetMinutes": 480},
                             {"priority": "LOWEST", "targetMinutes": 960}]},
                  {"name": "解決", "startsOn": "REQUEST_CREATED", "stopsOn": "RESOLVED",
                   "pausedIn": ["WAITING_FOR_CUSTOMER"],
                   "goals": [{"priority": "HIGHEST", "targetMinutes": 240}, {"priority": "HIGH", "targetMinutes": 480},
                             {"priority": "MEDIUM", "targetMinutes": 960}, {"priority": "LOW", "targetMinutes": 2400},
                             {"priority": "LOWEST", "targetMinutes": 4800}]}]}
                """);
        assertThat(readAll(get(metricsPath(), admin), "$.metrics[*].id"))
                .hasSize(2)
                .doesNotContainNull();
    }

    @Test
    @Requirement(id = "R69-0-105", value = "管理者は SLA の指標ごとに始める時・止める時・一時止める状態・優先度ごとの目標を決め、スタッフは依頼の画面でその時計を見られる")
    void anAdminDefinesMetricsAndAgentsSeeTheirClocksOnARequest() {
        Map<String, Object> untilWork = metric(
                null,
                " 作業開始まで ",
                "REQUEST_CREATED",
                "WORK_STARTED",
                List.of(),
                List.of(goal("MEDIUM", 60), goal("HIGH", 30)));
        Map<String, Object> working = metric(
                null,
                "作業時間",
                "WORK_STARTED",
                "RESOLVED",
                List.of("WAITING_FOR_CUSTOMER"),
                List.of(goal("MEDIUM", 480)));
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
                .isLenientlyEqualTo(expected);
        assertThat(get(metricsPath(), admin)).bodyJson().isLenientlyEqualTo(expected);
        assertThat(readAll(get(metricsPath(), admin), "$.metrics[*].name")).hasSize(2);

        String key = submit();
        assertThat(sla(key)).bodyJson().isLenientlyEqualTo("""
                [{"clocks": [{"metric": "作業開始まで", "phase": "RUNNING", "goalMinutes": 60}]}]""");
        assertThat(transition(key, "IN_PROGRESS", agent)).hasStatusOk();
        assertThat(sla(key)).bodyJson().isLenientlyEqualTo("""
                [{"clocks": [{"metric": "作業開始まで", "phase": "STOPPED", "goalMinutes": 60},
                             {"metric": "作業時間", "phase": "RUNNING", "goalMinutes": 480}]}]""");

        MvcTestResult log = get("/api/audit-log?area=SERVICES", admin);
        assertThat(readAll(
                        log,
                        "$.entries[?(@.subject == '" + itServiceKey + "' && @.action == 'SLA_METRICS_CHANGED')]"
                                + ".changes[0].after"))
                .containsExactly("作業開始まで（開始: 依頼の作成、停止: 作業の開始、一時停止: なし、目標: HIGH 30 分 / MEDIUM 60 分）、"
                        + "作業時間（開始: 作業の開始、停止: 解決、一時停止: お客様の返信待ち、目標: MEDIUM 480 分）");
        assertThat(put(metricsPath(), Map.of("metrics", saved()), admin)).hasStatusOk();
        assertThat(readAll(
                        get("/api/audit-log?area=SERVICES", admin),
                        "$.entries[?(@.subject == '" + itServiceKey + "' && @.action == 'SLA_METRICS_CHANGED')]"))
                .hasSize(1);
    }

    @Test
    @Requirement(id = "R69-0-108", value = "リクエストタイプの SLA の目標は指標のその優先度の目標だけを置き換え、指標を変えても残した指標の目標は残り、外した指標の目標は消える")
    void aKeptMetricKeepsTheGoalsOfRequestTypesAndARemovedOneLosesThem() {
        String resolution = metricIdOf("解決");
        String firstResponse = metricIdOf("初回応答");
        String typeGoals = "/api/services/" + itServiceKey + "/request-types/" + typeId + "/sla-goals";
        assertThat(put(
                        typeGoals,
                        Map.of(
                                "goals",
                                List.of(
                                        Map.of("metricId", resolution, "priority", "MEDIUM", "targetMinutes", 120),
                                        Map.of("metricId", firstResponse, "priority", "MEDIUM", "targetMinutes", 30))),
                        admin))
                .hasStatusOk();

        assertThat(put(
                        metricsPath(),
                        Map.of(
                                "metrics",
                                List.of(metric(
                                        resolution,
                                        "解決まで",
                                        "REQUEST_CREATED",
                                        "RESOLVED",
                                        List.of(),
                                        List.of(goal("MEDIUM", 600))))),
                        admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.metrics[0].id")
                .isEqualTo(resolution);

        assertThat(get(typeGoals, admin)).bodyJson().isStrictlyEqualTo("""
                {"goals": [{"metricId": "%s", "priority": "MEDIUM", "targetMinutes": 120}]}""".formatted(resolution));
        assertThat(sla(submit())).bodyJson().isLenientlyEqualTo("""
                [{"clocks": [{"metric": "解決まで", "goalMinutes": 120}]}]""");
    }

    @Test
    @Requirement(
            id = "R69-0-107",
            value = "SLA の指標は 1 つのサービスに 7 件までで名前は重ならず、目標は 1 分から 1,000 時間までの分単位で、始めと止めが同じ時の指標は作れない")
    void metricsMustBeFewUniqueAndKeepOnlyTheirOwnIds() {
        Map<String, Object> valid =
                metric(null, "指標", "REQUEST_CREATED", "RESOLVED", List.of(), List.of(goal("LOW", 60)));
        assertThat(put(metricsPath(), Map.of("metrics", List.of(valid, valid)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(metricsPath(), Map.of("metrics", metrics(8)), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        metricsPath(),
                        Map.of(
                                "metrics",
                                List.of(metric(
                                        null,
                                        "指標",
                                        "REQUEST_CREATED",
                                        "RESOLVED",
                                        List.of(),
                                        List.of(goal("LOW", 60), goal("LOW", 90))))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        metricsPath(),
                        Map.of(
                                "metrics",
                                List.of(metric(null, "指標", "WORK_STARTED", "WORK_STARTED", List.of(), List.of()))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        metricsPath(),
                        Map.of("metrics", List.of(metric(null, "指標", "SOMETIME", "RESOLVED", List.of(), List.of()))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        String other = "SM" + RUNS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", other, "name", "別の指標", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String foreign = readAll(get("/api/services/" + other + "/sla-metrics", admin), "$.metrics[*].id")
                .getFirst();
        assertThat(put(
                        metricsPath(),
                        Map.of(
                                "metrics",
                                List.of(metric(foreign, "指標", "REQUEST_CREATED", "RESOLVED", List.of(), List.of()))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        String resolution = metricIdOf("解決");
        assertThat(put(
                        metricsPath(),
                        Map.of(
                                "metrics",
                                List.of(
                                        metric(resolution, "解決", "REQUEST_CREATED", "RESOLVED", List.of(), List.of()),
                                        metric(
                                                resolution,
                                                "解決 2",
                                                "REQUEST_CREATED",
                                                "RESOLVED",
                                                List.of(),
                                                List.of()))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get(metricsPath(), admin), "$.metrics[*].name")).containsExactly("初回応答", "解決");

        assertThat(put(metricsPath(), Map.of("metrics", metrics(7)), admin)).hasStatusOk();
        assertThat(readAll(get(metricsPath(), admin), "$.metrics[*].name")).hasSize(7);
    }

    @Test
    @Requirement(id = "R69-0-109", value = "SLA の指標を変えられるのは管理者で、エージェントは見るだけ、お客様は依頼の SLA の時計を見られない")
    void onlyAdminsAndLeadsDefineMetricsAndOnlyStaffSeeClocks() {
        String key = submit();
        assertThat(get(metricsPath(), agent)).hasStatusOk();
        assertThat(put(metricsPath(), Map.of("metrics", List.of()), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/services/NOPE/sla-metrics", admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/sla?requests=" + key, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(metricsPath(), Map.of("metrics", List.of()), admin)).hasStatusOk();
        assertThat(sla(key)).bodyJson().isLenientlyEqualTo("""
                [{"clocks": []}]""");
    }

    private List<Map<String, Object>> saved() {
        return JsonPath.read(body(get(metricsPath(), admin)), "$.metrics");
    }

    private String metricIdOf(String name) {
        List<String> ids = readAll(get(metricsPath(), admin), "$.metrics[?(@.name == '" + name + "')].id");
        return ids.getFirst();
    }

    private static List<Map<String, Object>> metrics(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> metric(null, "指標" + i, "REQUEST_CREATED", "RESOLVED", List.of(), List.of()))
                .toList();
    }

    private MvcTestResult sla(String key) {
        return get("/api/sla?requests=" + key, agent);
    }

    private String metricsPath() {
        return "/api/services/" + itServiceKey + "/sla-metrics";
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "相談", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private static Map<String, Object> metric(
            @Nullable String id,
            String name,
            String startsOn,
            String stopsOn,
            List<String> pausedIn,
            List<Map<String, Object>> goals) {
        Map<String, Object> metric = new HashMap<>(
                Map.of("name", name, "startsOn", startsOn, "stopsOn", stopsOn, "pausedIn", pausedIn, "goals", goals));
        metric.put("id", id);
        return metric;
    }

    private static Map<String, Object> goal(String priority, int minutes) {
        return Map.of("priority", priority, "targetMinutes", minutes);
    }
}
