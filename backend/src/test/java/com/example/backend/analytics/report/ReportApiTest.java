package com.example.backend.analytics.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ReportApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String agentId = "";
    private String itServiceKey = "";
    private String question = "";
    private String outage = "";
    private LocalDate today = LocalDate.now(ZoneId.of("Asia/Tokyo"));

    @BeforeEach
    void setUp() {
        admin = signedIn("report.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("report.agent@example.com", "担当者", "AGENT");
        alice = signedIn("report.alice@example.com", "アリス", "CUSTOMER");
        agentId = idOf("report.agent@example.com");
        today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
        itServiceKey = "RP" + KEYS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "集計", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        question = createType("相談", "SERVICE_REQUEST");
        outage = createType("故障", "INCIDENT");
    }

    @Test
    @Requirement(
            id = "R69-0-288",
            value = "スタッフはサービスのレポートで、期間の日ごとの作成と解決の件数、SLA の達成と超過、満足度、担当者・作業の種類・リクエストタイプごとの件数を見られる")
    void theReportCountsTheRequestsOfThePeriod() {
        String answered = submit(question);
        String waiting = submit(question);
        submit(outage);
        String older = submit(question);
        backdate(older, 10);

        assign(answered);
        assign(waiting);
        assertThat(post("/api/requests/" + answered + "/comments", Map.of("body", "直しました", "internal", false), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/requests/" + waiting + "/comments", Map.of("body", "確認します", "internal", false), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(transition(answered, "RESOLVED", agent)).hasStatusOk();
        assertThat(transition(older, "RESOLVED", agent)).hasStatusOk();
        assertThat(put("/api/requests/" + answered + "/satisfaction", Map.of("rating", 4, "comment", ""), alice))
                .hasStatusOk();

        MvcTestResult report = report(today, today);

        assertThat(report).hasStatusOk();
        assertThat(report)
                .bodyJson()
                .extractingPath("$.days")
                .isEqualTo(List.of(Map.of("date", today.toString(), "created", 3, "resolved", 2)));
        assertThat(report)
                .bodyJson()
                .extractingPath("$.sla")
                .isEqualTo(List.of(
                        Map.of("metric", "初回応答", "met", 2, "breached", 0),
                        Map.of("metric", "解決", "met", 1, "breached", 0)));
        assertThat(report).bodyJson().extractingPath("$.ratings").isEqualTo(List.of(0, 0, 0, 1, 0));
        assertThat(report).bodyJson().extractingPath("$.speed.responded").isEqualTo(2);
        assertThat(report).bodyJson().extractingPath("$.speed.resolved").isEqualTo(1);
        assertThat(report)
                .bodyJson()
                .extractingPath("$.firstContact")
                .isEqualTo(Map.of("resolved", 1, "resolvedAtFirstContact", 1));
        assertThat(report)
                .bodyJson()
                .extractingPath("$.speed.meanMinutesToRespond")
                .isNotNull();
        assertThat(report)
                .bodyJson()
                .extractingPath("$.speed.meanMinutesToResolve")
                .isNotNull();
        assertThat(report)
                .bodyJson()
                .extractingPath("$.byAssignee")
                .isEqualTo(List.of(
                        Map.of("assignee", Map.of("id", agentId, "displayName", "担当者"), "total", 2, "open", 1),
                        nobody(1, 1)));
        assertThat(report)
                .bodyJson()
                .extractingPath("$.byWorkCategory")
                .isEqualTo(List.of(
                        Map.of("category", "SERVICE_REQUEST", "total", 2), Map.of("category", "INCIDENT", "total", 1)));
        assertThat(report)
                .bodyJson()
                .extractingPath("$.byRequestType")
                .isEqualTo(List.of(Map.of("name", "相談", "total", 2), Map.of("name", "故障", "total", 1)));

        MvcTestResult earlier = report(today.minusDays(10), today.minusDays(9));
        assertThat(earlier).bodyJson().extractingPath("$.days[*].created").isEqualTo(List.of(1, 0));
        assertThat(earlier).bodyJson().extractingPath("$.byAssignee").isEqualTo(List.of(nobody(1, 0)));
        assertThat(earlier).bodyJson().extractingPath("$.ratings").isEqualTo(List.of(0, 0, 0, 0, 0));
        assertThat(earlier)
                .bodyJson()
                .extractingPath("$.sla")
                .isEqualTo(List.of(
                        Map.of("metric", "初回応答", "met", 0, "breached", 1),
                        Map.of("metric", "解決", "met", 0, "breached", 1)));
    }

    @Test
    @Requirement(id = "R69-0-288")
    void theReportCountsEveryMetricOfTheService() {
        assertThat(put(
                        "/api/services/" + itServiceKey + "/sla-metrics",
                        Map.of(
                                "metrics",
                                List.of(
                                        customMetric("作業開始まで", "WORK_STARTED", "MEDIUM"),
                                        customMetric("急ぎの解決", "RESOLVED", "HIGHEST"))),
                        admin))
                .hasStatusOk();
        String started = submit(question);
        submit(question);
        String late = submit(outage);
        backdate(late, 10);
        assertThat(transition(started, "IN_PROGRESS", agent)).hasStatusOk();

        MvcTestResult report = report(today.minusDays(10), today);

        assertThat(report)
                .bodyJson()
                .extractingPath("$.sla")
                .isEqualTo(List.of(
                        Map.of("metric", "作業開始まで", "met", 1, "breached", 1),
                        Map.of("metric", "急ぎの解決", "met", 0, "breached", 0)));
        assertThat(report(today.minusDays(9), today))
                .bodyJson()
                .extractingPath("$.sla[0]")
                .isEqualTo(Map.of("metric", "作業開始まで", "met", 1, "breached", 0));
    }

    @Test
    @Requirement(id = "R69-0-289", value = "レポートの SLA は、止まった指標の結果を残し、名前を変えた指標は新しい名前で数え、再オープンした依頼の解決は測り直す")
    void theReportKeepsTheResultOfAMetricOnceItStops() {
        String answered = submit(question);
        assign(answered);
        assertThat(post("/api/requests/" + answered + "/comments", Map.of("body", "直しました", "internal", false), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(transition(answered, "RESOLVED", agent)).hasStatusOk();
        submit(question);
        backdate(answered, 10);
        backdate(itServiceKey + "-2", 10);

        assertThat(report(today.minusDays(10), today))
                .bodyJson()
                .extractingPath("$.sla")
                .isEqualTo(List.of(
                        Map.of("metric", "初回応答", "met", 1, "breached", 1),
                        Map.of("metric", "解決", "met", 1, "breached", 1)));

        assertThat(put(
                        "/api/services/" + itServiceKey + "/sla-metrics",
                        Map.of("metrics", List.of(customMetric("作業開始まで", "WORK_STARTED", "MEDIUM"))),
                        admin))
                .hasStatusOk();

        assertThat(report(today.minusDays(10), today))
                .bodyJson()
                .extractingPath("$.sla")
                .isEqualTo(List.of(
                        Map.of("metric", "作業開始まで", "met", 0, "breached", 1),
                        Map.of("metric", "初回応答", "met", 1, "breached", 0),
                        Map.of("metric", "解決", "met", 1, "breached", 0)));
    }

    @Test
    @Requirement(id = "R69-0-289")
    void aRenamedMetricKeepsItsResultsUnderItsNewName() {
        String answered = submit(question);
        assertThat(transition(answered, "RESOLVED", agent)).hasStatusOk();
        List<Map<String, Object>> metrics =
                JsonPath.read(body(get("/api/services/" + itServiceKey + "/sla-metrics", admin)), "$.metrics");
        List<Map<String, Object>> renamed = metrics.stream()
                .map(metric -> {
                    Map<String, Object> copy = new HashMap<>(metric);
                    copy.computeIfPresent("name", (field, name) -> name.equals("初回応答") ? "最初の返信" : name);
                    return copy;
                })
                .toList();
        assertThat(put("/api/services/" + itServiceKey + "/sla-metrics", Map.of("metrics", renamed), admin))
                .hasStatusOk();

        assertThat(readAll(report(today, today), "$.sla[*].metric")).containsExactly("最初の返信", "解決");
    }

    @Test
    @Requirement(id = "R69-0-289")
    void reopeningARequestLetsItsResolutionBeMeasuredAgain() {
        String reopened = submit(question);
        assertThat(transition(reopened, "RESOLVED", agent)).hasStatusOk();
        assertThat(keptMetrics(reopened)).containsExactly("初回応答", "解決");

        assertThat(transition(reopened, "WAITING_FOR_SUPPORT", agent)).hasStatusOk();
        assertThat(keptMetrics(reopened)).containsExactly("初回応答");

        assertThat(transition(reopened, "RESOLVED", agent)).hasStatusOk();
        assertThat(keptMetrics(reopened)).containsExactly("初回応答", "解決");
    }

    @Test
    @Requirement(id = "R69-0-292", value = "レポートは期間の変更の依頼を、実施後のレビューの結果 (成功・一部失敗・失敗) ごとに数える")
    void theReportCountsChangesByTheResultOfTheirReview() {
        String change = createType("サーバーの更新", "CHANGE");
        String succeeded = submit(change);
        String failed = submit(change);
        submit(change);
        String incident = submit(outage);
        for (String key : List.of(succeeded, failed, incident)) {
            assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();
        }
        assertThat(put(
                        "/api/requests/" + succeeded + "/change-record/review",
                        Map.of("result", "SUCCESS", "notes", ""),
                        agent))
                .hasStatusOk();
        assertThat(put(
                        "/api/requests/" + failed + "/change-record/review",
                        Map.of("result", "FAILED", "notes", "戻した"),
                        agent))
                .hasStatusOk();

        assertThat(report(today, today))
                .bodyJson()
                .extractingPath("$.changes")
                .isEqualTo(Map.of("changes", 3, "succeeded", 1, "partlySucceeded", 0, "failed", 1));
    }

    @Test
    @Requirement(id = "R69-0-288")
    void anEmptyPeriodHasZeroesForEveryDay() {
        MvcTestResult report = report(today.minusDays(2), today.minusDays(1));

        assertThat(readAll(report, "$.days[*].date"))
                .containsExactly(
                        today.minusDays(2).toString(), today.minusDays(1).toString());
        assertThat(report).bodyJson().extractingPath("$.days[*].resolved").isEqualTo(List.of(0, 0));
        assertThat(report)
                .bodyJson()
                .extractingPath("$.sla")
                .isEqualTo(List.of(
                        Map.of("metric", "初回応答", "met", 0, "breached", 0),
                        Map.of("metric", "解決", "met", 0, "breached", 0)));
        assertThat(report).bodyJson().isLenientlyEqualTo("""
                        {"speed": {"responded": 0, "meanMinutesToRespond": null,
                                   "resolved": 0, "meanMinutesToResolve": null},
                         "firstContact": {"resolved": 0, "resolvedAtFirstContact": 0},
                         "changes": {"changes": 0, "succeeded": 0, "partlySucceeded": 0, "failed": 0}}""");
        assertThat(readAll(report, "$.byAssignee")).isEmpty();
        assertThat(readAll(report, "$.byWorkCategory")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-293", value = "サービスのレポートはスタッフだけが見られ、期間は 92 日までで、直近の日数で選ぶとサービスのタイムゾーンの今日で終わる")
    void theLastDaysEndTodayInTheTimeZoneOfTheItService() {
        var _ = calendarOf(itServiceKey);
        for (String zone : List.of("Pacific/Kiritimati", "Pacific/Pago_Pago")) {
            jdbc.sql("""
                            UPDATE department_calendars SET time_zone = :zone
                            WHERE department_id = (SELECT department_id FROM services WHERE key = :key)
                            """).param("zone", zone).param("key", itServiceKey).update();
            LocalDate local = LocalDate.now(ZoneId.of(zone));

            MvcTestResult report = get("/api/services/" + itServiceKey + "/report?days=7", agent);

            assertThat(readAll(report, "$.days[*].date"))
                    .containsExactlyElementsOf(local.minusDays(6)
                            .datesUntil(local.plusDays(1))
                            .map(LocalDate::toString)
                            .toList());
        }
        assertThat(get("/api/services/" + itServiceKey + "/report?days=92", agent))
                .hasStatusOk();
        assertThat(get("/api/services/" + itServiceKey + "/report?days=93", agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/services/" + itServiceKey + "/report?days=0", agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/services/" + itServiceKey + "/report?days=1", agent))
                .bodyJson()
                .extractingPath("$.days.length()")
                .isEqualTo(1);
    }

    @Test
    @Requirement(id = "R69-0-293")
    void theReportIsForStaffAndSpansUpToAQuarter() {
        assertThat(report(today, today.minusDays(1))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(report(today.minusDays(91), today)).hasStatusOk();
        assertThat(report(today.minusDays(92), today)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/services/" + itServiceKey + "/report?from=" + today, agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/services/" + itServiceKey + "/report?to=" + today, agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/services/" + itServiceKey + "/report?from=" + today + "&to=" + today, alice))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/services/NOPE/report?from=" + today + "&to=" + today, agent))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    private static Map<String, @Nullable Object> nobody(int total, int open) {
        Map<String, @Nullable Object> row = new HashMap<>();
        row.put("assignee", null);
        row.put("total", total);
        row.put("open", open);
        return row;
    }

    private static Map<String, Object> customMetric(String name, String stopsOn, String priority) {
        return Map.of(
                "name",
                name,
                "startsOn",
                "REQUEST_CREATED",
                "stopsOn",
                stopsOn,
                "pausedIn",
                List.of(),
                "goals",
                List.of(Map.of("priority", priority, "targetMinutes", 60)));
    }

    private void backdate(String key, int days) {
        jdbc.sql("UPDATE service_requests SET created_at = created_at - make_interval(days => :days)"
                        + " WHERE number = :number"
                        + " AND service_id = (SELECT id FROM services WHERE key = :itService)")
                .param("days", days)
                .param("number", Integer.parseInt(key.substring(key.indexOf('-') + 1)))
                .param("itService", itServiceKey)
                .update();
    }

    private List<@Nullable String> keptMetrics(String key) {
        return jdbc.sql("""
                        SELECT k.metric_name FROM request_sla_results k
                        JOIN service_requests r ON r.id = k.request_id JOIN services s ON s.id = r.service_id
                        WHERE s.key || '-' || r.number = :key
                        ORDER BY k.metric_name
                        """).param("key", key).query(String.class).list();
    }

    private MvcTestResult report(LocalDate from, LocalDate to) {
        return get("/api/services/" + itServiceKey + "/report?from=" + from + "&to=" + to, agent);
    }

    private void assign(String key) {
        assertThat(put("/api/requests/" + key + "/assignee", Map.of("assigneeId", agentId), agent))
                .hasStatusOk();
    }

    private String createType(String name, String category) {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/request-types",
                Map.of("name", name, "description", "", "workCategory", category, "fields", List.of()),
                admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private String submit(String typeId) {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "困っています", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
