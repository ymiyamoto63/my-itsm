package com.example.backend.analytics.worklog;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.analytics.worklog.application.WorkLogBook;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class WorkLogApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor other;
    private RequestPostProcessor alice;
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("worklog.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("worklog.agent@example.com", "担当 花子", "AGENT");
        other = signedIn("worklog.other@example.com", "別の 次郎", "AGENT");
        alice = signedIn("worklog.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = "WL" + RUNS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "作業時間", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-297", value = "スタッフは依頼に作業時間を記録でき、依頼ごとの記録と合計の時間を見られる")
    void agentsLogTimeOnARequestAndSeeTheTotal() {
        String key = submit("VPN に繋がらない");
        assertThat(log(key, 90, "2026-11-02", "  設定を確認  ", agent))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of(
                        "author",
                        Map.of("displayName", "担当 花子"),
                        "minutes",
                        90,
                        "workedOn",
                        "2026-11-02",
                        "note",
                        "設定を確認",
                        "changeable",
                        true)));
        log(key, 30, "2026-11-03", "", other);

        assertThat(get(logsPath(key), agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of(
                        "totalMinutes",
                        120,
                        "entries",
                        List.of(
                                Map.of("minutes", 30, "workedOn", "2026-11-03", "changeable", false),
                                Map.of("minutes", 90, "workedOn", "2026-11-02", "changeable", true)))));
        assertThat(get("/api/requests/" + itServiceKey + "-999/work-logs", agent))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(log(itServiceKey + "-999", 10, "2026-11-02", "", agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-298", value = "作業時間の記録を変え、消せるのは、記録した人と管理者だけ")
    void onlyTheAuthorOrAnAdminChangesALog() {
        String key = submit("プリンターが動かない");
        String id = read(log(key, 15, "2026-11-02", "最初", agent), "$.id");
        Map<String, Object> changed = Map.of("minutes", 45, "workedOn", "2026-11-04", "note", "直した");

        assertThat(put("/api/work-logs/" + id, changed, other)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete("/api/work-logs/" + id, other)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/work-logs/" + id, changed, agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(
                        Map.of("id", id, "minutes", 45, "workedOn", "2026-11-04", "note", "直した")));
        assertThat(get(logsPath(key), admin))
                .bodyJson()
                .extractingPath("$.entries[0].changeable")
                .isEqualTo(true);
        assertThat(put("/api/work-logs/" + id, Map.of("minutes", 5, "workedOn", "2026-11-04", "note", ""), admin))
                .hasStatusOk();

        assertThat(delete("/api/work-logs/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get(logsPath(key), agent))
                .bodyJson()
                .extractingPath("$.totalMinutes")
                .isEqualTo(0);
        assertThat(delete("/api/work-logs/" + id, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/work-logs/" + id, changed, agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-299", value = "作業時間はスタッフだけが扱え、1 件の記録は 1〜1440 分、メモは 1000 文字まで、1 つの依頼に 1000 件まで")
    void logsHaveLimitsAndAreOnlyForStaff() {
        String key = submit("お客様の依頼");
        assertThat(log(key, 0, "2026-11-02", "", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(log(key, 1, "2026-11-02", "", agent)).hasStatus(HttpStatus.CREATED);
        assertThat(log(key, 1440, "2026-11-02", "", agent)).hasStatus(HttpStatus.CREATED);
        assertThat(log(key, 1441, "2026-11-02", "", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(log(key, 10, "2026-11-02", "あ".repeat(1_000), agent)).hasStatus(HttpStatus.CREATED);
        assertThat(log(key, 10, "2026-11-02", "あ".repeat(1_001), agent)).hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(get(logsPath(key), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(log(key, 10, "2026-11-02", "", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(reportPath("2026-11-01", "2026-11-30"), alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-299")
    void aRequestHoldsALimitedNumberOfLogs() {
        String key = submit("長く続く依頼");
        for (int i = 1; i < WorkLogBook.MAX_PER_REQUEST; i++) {
            jdbc.sql("""
                            INSERT INTO work_logs (request_id, author_id, minutes, worked_on, note)
                            SELECT r.id, u.id, 1, DATE '2026-11-02', ''
                            FROM service_requests r JOIN services p ON p.id = r.service_id, users u
                            WHERE p.key = :key AND u.email = 'worklog.agent@example.com'
                            """).param("key", itServiceKey).update();
        }
        assertThat(log(key, 1, "2026-11-02", "", agent)).hasStatus(HttpStatus.CREATED);
        assertThat(log(key, 1, "2026-11-02", "", agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-300", value = "作業時間の集計は、期間に入る作業日の記録を、人ごとと依頼ごとに合計する")
    void theReportTotalsTimeByPersonAndRequestWithinThePeriod() {
        String vpn = submit("VPN");
        String mail = submit("メール");
        log(vpn, 60, "2026-11-01", "", agent);
        log(vpn, 30, "2026-11-30", "", other);
        log(mail, 120, "2026-11-15", "", other);
        log(mail, 45, "2026-11-15", "", agent);
        log(mail, 500, "2026-10-31", "", agent);
        log(mail, 500, "2026-12-01", "", agent);

        assertThat(get(reportPath("2026-11-01", "2026-11-30"), agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of(
                        "totalMinutes",
                        255,
                        "people",
                        List.of(
                                Map.of("person", Map.of("displayName", "別の 次郎"), "minutes", 150, "entries", 2),
                                Map.of("person", Map.of("displayName", "担当 花子"), "minutes", 105, "entries", 2)),
                        "requests",
                        List.of(
                                Map.of("key", mail, "summary", "メール", "minutes", 165),
                                Map.of("key", vpn, "summary", "VPN", "minutes", 90)))));

        assertThat(get(reportPath("2026-11-16", "2026-11-29"), agent))
                .bodyJson()
                .extractingPath("$.totalMinutes")
                .isEqualTo(0);
        assertThat(get(reportPath("2026-11-30", "2026-11-01"), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/services/" + itServiceKey + "/work-report?from=2026-11-01", agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/services/NOPE/work-report?from=2026-11-01&to=2026-11-30", agent))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    private String logsPath(String key) {
        return "/api/requests/" + key + "/work-logs";
    }

    private String reportPath(String from, String to) {
        return "/api/services/" + itServiceKey + "/work-report?from=" + from + "&to=" + to;
    }

    private MvcTestResult log(String key, int minutes, String workedOn, String note, RequestPostProcessor who) {
        return post(logsPath(key), Map.of("minutes", minutes, "workedOn", workedOn, "note", note), who);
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
