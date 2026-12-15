package com.example.backend.servicedesk.recurringwork;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.servicedesk.recurringwork.application.RecurringWorkClock;
import com.example.backend.servicedesk.recurringwork.application.RecurringWorks;
import com.example.backend.servicedesk.recurringwork.domain.RecurringWorkId;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class RecurringWorkApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();
    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");

    @Autowired
    private RecurringWorkClock clock;

    @Autowired
    private RecurringWorks works;

    private RequestPostProcessor admin;
    private RequestPostProcessor lead;
    private RequestPostProcessor member;
    private RequestPostProcessor alice;
    private String memberEmail = "";
    private String aliceEmail = "";
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        admin = signedIn("recurring.admin@example.com", "管理者", "ADMIN");
        String leadEmail = "recurring" + run + ".lead@example.com";
        memberEmail = "recurring" + run + ".member@example.com";
        lead = signedIn(leadEmail, "責任者", "AGENT");
        member = signedIn(memberEmail, "担当 花子", "AGENT");
        aliceEmail = "recurring" + run + ".alice@example.com";
        alice = signedIn(aliceEmail, "アリス", "CUSTOMER");
        itServiceKey = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "定期", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = typeIn(itServiceKey);
        handOnlyTo(itServiceKey, List.of(leadEmail, memberEmail), admin);
        setDepartmentRole(itServiceKey, leadEmail, "LEAD");
    }

    @Test
    @Requirement(id = "R61-1-1", value = "主管部の責任者が決めた定期作業の予定から、時刻に依頼が 1 件だけ作られ、次の日時に進む")
    void aLeadSchedulesWorkAndTheClockRaisesTheRequestOnce() {
        LocalDate today = LocalDate.now(TOKYO);
        MvcTestResult added = post(uri(), daily("{日付} の点検", idOf(memberEmail)), lead);
        assertThat(added).hasStatus(HttpStatus.CREATED);
        String id = read(added, "$.id");
        String tomorrow = at(today.plusDays(1));
        assertThat(read(added, "$.nextRunAt")).isEqualTo(tomorrow);
        assertThat(readAll(
                        get("/api/audit-log?area=SERVICES", admin),
                        "$.entries[?(@.action == 'RECURRING_WORK_ADDED')].subject"))
                .contains(itServiceKey + " / {日付} の点検");
        assertThat(readAll(
                        get("/api/audit-log?area=SERVICES", admin),
                        "$.entries[?(@.subject == '" + itServiceKey
                                + " / {日付} の点検' && @.action == 'RECURRING_WORK_ADDED')].changes[0].after"))
                .singleElement()
                .asString()
                .startsWith("{日付} の点検 / 毎日 00:00 KEEP ")
                .endsWith("〜 / 担当 花子");

        jdbc.sql("UPDATE recurring_works SET next_run_at = :at::timestamptz WHERE id = :id::uuid")
                .param("at", at(today))
                .param("id", id)
                .update();
        clock.tick();
        clock.tick();
        assertThat(works.advance(new RecurringWorkId(UUID.fromString(id)), Instant.EPOCH, null))
                .isFalse();

        String summary = today.getYear() + "年" + today.getMonthValue() + "月" + today.getDayOfMonth() + "日 の点検";
        List<String> raised = jdbc.sql("""
                        SELECT r.summary || ' / ' || r.priority || ' / ' || u.email FROM service_requests r
                        JOIN services s ON s.id = r.service_id JOIN users u ON u.id = r.reporter_id
                        WHERE s.key = :key
                        """)
                .param("key", itServiceKey)
                .query((rs, row) -> rs.getString(1))
                .list();
        assertThat(raised).containsExactly(summary + " / HIGH / " + memberEmail);
        assertThat(readAll(get(uri(), member), "$[*].nextRunAt")).containsExactly(tomorrow);

        Map<String, Object> stopped = daily("{日付} の点検", idOf(memberEmail));
        stopped.put("enabled", false);
        assertThat(put(uri() + "/" + id, stopped, lead))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.nextRunAt")
                .isNull();
        assertThat(readAll(
                        get("/api/audit-log?area=SERVICES", admin),
                        "$.entries[?(@.action == 'RECURRING_WORK_CHANGED' && @.subject == '" + itServiceKey
                                + " / {日付} の点検')].changes[0].after"))
                .singleElement()
                .asString()
                .endsWith("〜 / 停止中 / 担当 花子");
        assertThat(put(uri() + "/" + id, stopped, lead)).hasStatusOk();
        assertThat(readAll(
                        get("/api/audit-log?area=SERVICES", admin),
                        "$.entries[?(@.action == 'RECURRING_WORK_CHANGED' && @.subject == '" + itServiceKey
                                + " / {日付} の点検')].changes[0].before"))
                .singleElement()
                .asString()
                .endsWith(" / 担当 花子");
        assertThat(delete(uri() + "/" + id, lead)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get(uri(), member), "$[*].id")).isEmpty();
        assertThat(delete(uri() + "/" + id, lead)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(
                        get("/api/audit-log?area=SERVICES", admin),
                        "$.entries[?(@.action == 'RECURRING_WORK_REMOVED')].subject"))
                .contains(itServiceKey + " / {日付} の点検");
    }

    @Test
    @Requirement(id = "R61-1-2", value = "定期作業を決められるのは、サービスの主管部の責任者と管理者だけ")
    void onlyLeadsOfTheOwningDepartmentAndAdminsScheduleWork() {
        Map<String, Object> work = daily("月次の点検", idOf(memberEmail));
        assertThat(post(uri(), work, member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(uri(), work, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(uri(), alice)).hasStatus(HttpStatus.FORBIDDEN);
        String id = read(post(uri(), work, admin), "$.id");
        assertThat(put(uri() + "/" + id, work, member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(uri() + "/" + id, member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(readAll(get(uri(), member), "$[*].reporter.displayName")).containsExactly("担当 花子");
    }

    @Test
    @Requirement(id = "R61-1-3", value = "定期作業の繰り返し・報告者・リクエストタイプは保存のときに確かめる")
    void aScheduleIsCheckedWhenItIsSaved() {
        Map<String, Object> weekly = daily("週次の点検", idOf(memberEmail));
        weekly.put("frequency", "WEEKLY");
        assertThat(post(uri(), weekly, lead)).hasStatus(HttpStatus.BAD_REQUEST);
        weekly.put("weekday", "MONDAY");
        assertThat(post(uri(), weekly, lead)).hasStatus(HttpStatus.CREATED);

        Map<String, Object> monthly = daily("月末の締め", idOf(memberEmail));
        monthly.put("frequency", "MONTHLY");
        monthly.put("monthDay", 32);
        assertThat(post(uri(), monthly, lead)).hasStatus(HttpStatus.BAD_REQUEST);
        monthly.put("monthDay", 31);
        monthly.put("intervalMonths", 13);
        assertThat(post(uri(), monthly, lead)).hasStatus(HttpStatus.BAD_REQUEST);
        monthly.put("intervalMonths", 12);
        assertThat(post(uri(), monthly, lead)).hasStatus(HttpStatus.CREATED);

        Map<String, Object> ended = daily("終わった作業", idOf(memberEmail));
        ended.put("endsOn", LocalDate.now(TOKYO).minusDays(1).toString());
        assertThat(post(uri(), ended, lead)).hasStatus(HttpStatus.BAD_REQUEST);
        ended.put("startsOn", LocalDate.now(TOKYO).minusDays(7).toString());
        assertThat(post(uri(), ended, lead))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .extractingPath("$.nextRunAt")
                .isNull();

        assertThat(post(uri(), daily("x".repeat(256), idOf(memberEmail)), lead)).hasStatus(HttpStatus.BAD_REQUEST);
        signedIn("recurring.outsider@example.com", "よその担当", "AGENT");
        assertThat(post(uri(), daily("よその人の依頼", idOf("recurring.outsider@example.com")), lead))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(uri(), daily("お客様の依頼", idOf(aliceEmail)), lead)).hasStatus(HttpStatus.CREATED);
        Map<String, Object> unknownType = daily("知らない種類", idOf(memberEmail));
        unknownType.put("requestTypeId", UUID.randomUUID().toString());
        assertThat(post(uri(), unknownType, lead)).hasStatus(HttpStatus.NOT_FOUND);

        jdbc.sql("UPDATE users SET deactivated_at = now() WHERE email = :email")
                .param("email", aliceEmail)
                .update();
        assertThat(post(uri(), daily("止めた人の依頼", idOf(aliceEmail)), lead)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R61-1-4", value = "1 つのサービスの定期作業は 50 件まで")
    void aServiceHoldsAtMostFiftyRecurringWorks() {
        for (int i = 0; i < 50; i++) {
            assertThat(post(uri(), daily("点検 " + i, idOf(memberEmail)), lead)).hasStatus(HttpStatus.CREATED);
        }
        assertThat(post(uri(), daily("点検 50", idOf(memberEmail)), lead)).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    @Requirement(id = "R69-0-396", value = "定期作業を止めると依頼が作られなくなり、止めたことが監査ログに残る")
    void aStoppedWorkRaisesNoRequestAndTheStopIsAudited() {
        LocalDate today = LocalDate.now(TOKYO);
        MvcTestResult added = post(uri(), daily("止める点検", idOf(memberEmail)), lead);
        assertThat(added).hasStatus(HttpStatus.CREATED);
        String id = read(added, "$.id");
        jdbc.sql("UPDATE recurring_works SET next_run_at = :at::timestamptz WHERE id = :id::uuid")
                .param("at", at(today))
                .param("id", id)
                .update();

        Map<String, Object> stopped = daily("止める点検", idOf(memberEmail));
        stopped.put("enabled", false);
        assertThat(put(uri() + "/" + id, stopped, lead)).hasStatusOk();
        clock.tick();
        jdbc.sql("UPDATE recurring_works SET next_run_at = :at::timestamptz WHERE id = :id::uuid")
                .param("at", at(today))
                .param("id", id)
                .update();
        clock.tick();

        assertThat(jdbc.sql("""
                        SELECT count(*) FROM service_requests r JOIN services s ON s.id = r.service_id
                        WHERE s.key = :key
                        """).param("key", itServiceKey).query(Integer.class).single())
                .isZero();
        String changed = "$.entries[?(@.action == 'RECURRING_WORK_CHANGED' && @.subject == '" + itServiceKey
                + " / 止める点検')].changes[0]";
        MvcTestResult log = get("/api/audit-log?area=SERVICES", admin);
        assertThat(readAll(log, changed + ".before")).singleElement().asString().doesNotContain("停止中");
        assertThat(readAll(log, changed + ".after")).singleElement().asString().contains(" / 停止中 / ");
    }

    private String typeIn(String key) {
        return read(
                post(
                        "/api/services/" + key + "/request-types",
                        Map.of("name", "点検", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    private String uri() {
        return "/api/services/" + itServiceKey + "/recurring-works";
    }

    private Map<String, Object> daily(String summary, String reporterId) {
        Map<String, Object> work = new HashMap<>();
        work.put("requestTypeId", typeId);
        work.put("summary", summary);
        work.put("details", "手順書に沿って確かめる");
        work.put("reporterId", reporterId);
        work.put("priority", "HIGH");
        work.put("frequency", "DAILY");
        work.put("intervalMonths", 1);
        work.put("time", "00:00");
        work.put("startsOn", LocalDate.now(TOKYO).toString());
        work.put("holidayPolicy", "KEEP");
        work.put("enabled", true);
        return work;
    }

    private static String at(LocalDate date) {
        return DateTimeFormatter.ISO_INSTANT.format(ZonedDateTime.of(date.atStartOfDay(), TOKYO));
    }
}
