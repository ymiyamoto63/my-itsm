package com.example.backend.itsm.maintenancewindow;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class MaintenanceWindowApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String run = "";
    private String itService = "";
    private String typeId = "";
    private String company = "";
    private String companyName = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet() + "-" + System.nanoTime();
        admin = signedIn("window.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("window.agent@example.com", "担当者", "AGENT");
        alice = signedIn("window.alice@example.com", "アリス", "CUSTOMER");
        itService = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", itService, "name", "変更 " + run, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itService + "/request-types",
                        Map.of("name", "構成の変更", "description", "", "workCategory", "CHANGE", "fields", List.of()),
                        admin),
                "$.id");
        companyName = "東西物産 " + run;
        company = read(post("/api/customer-companies", Map.of("name", companyName), admin), "$.id");
    }

    @Test
    @Requirement(id = "R69-0-340", value = "管理者は顧客企業ごとに、作業してよい曜日と時刻をメンテナンスの時間帯として決められ、変更は監査ログに残る")
    void anAdminKeepsTheWeeklyWindowsOfACompany() {
        assertThat(readAll(get(uri(), admin), "$.windows")).isEmpty();

        MvcTestResult saved = put(
                uri(),
                Map.of("windows", List.of(window("SATURDAY", "22:00", "06:00"), window("TUESDAY", "01:00", "05:00"))),
                admin);

        assertThat(saved).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"windows": [
                  {"day": "TUESDAY", "start": "01:00:00", "end": "05:00:00"},
                  {"day": "SATURDAY", "start": "22:00:00", "end": "06:00:00"}]}
                """);
        assertThat(put(uri(), Map.of("windows", List.of(window("TUESDAY", "01:00", "05:00"))), admin))
                .hasStatusOk();
        assertThat(put(uri(), Map.of("windows", List.of(window("TUESDAY", "01:00", "05:00"))), admin))
                .hasStatusOk();
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(get("/api/audit-log?area=USERS", admin)),
                        "$.entries[?(@.subject == '" + companyName
                                + "' && @.action == 'MAINTENANCE_WINDOWS_CHANGED')].changes[*]"))
                .containsExactly(
                        Map.of(
                                "field", "maintenanceWindows",
                                "before", "火 01:00〜05:00、土 22:00〜06:00",
                                "after", "火 01:00〜05:00"),
                        Map.of("field", "maintenanceWindows", "before", "", "after", "火 01:00〜05:00、土 22:00〜06:00"));
    }

    @Test
    @Requirement(id = "R69-0-341", value = "メンテナンスの時間帯を扱えるのは管理者だけで、1 つの顧客企業に 14 件まで、同じ曜日と開始時刻のものは 1 つだけ")
    void onlyAdminsKeepWindowsAndEachStartsOnceADayUpToFourteen() {
        assertThat(get(uri(), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(uri(), Map.of("windows", List.of()), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/customer-companies/" + UUID.randomUUID() + "/maintenance-windows", admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(uri(), Map.of("windows", List.of(window("MONDAY", "01:00", "01:00"))), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        uri(),
                        Map.of(
                                "windows",
                                List.of(window("MONDAY", "01:00", "02:00"), window("MONDAY", "01:00", "03:00"))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        List<Map<String, String>> fourteen = IntStream.range(0, 14)
                .mapToObj(hour -> window("MONDAY", "%02d:00".formatted(hour), "%02d:30".formatted(hour)))
                .toList();
        assertThat(put(uri(), Map.of("windows", fourteen), admin)).hasStatusOk();
        List<Map<String, String>> fifteen = IntStream.range(0, 15)
                .mapToObj(hour -> window("MONDAY", "%02d:00".formatted(hour), "%02d:30".formatted(hour)))
                .toList();
        assertThat(put(uri(), Map.of("windows", fifteen), admin)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-342", value = "変更の依頼には、影響するサービスを契約する顧客企業のメンテナンスの時間帯を出し、日をまたぐ時間帯も含めて実施の時間帯が収まるかを示す")
    void aChangeShowsTheWindowsOfTheContractedCompaniesOfTheServicesItAffects() {
        String catalogService = createService("基幹網 " + run, "TIER_1", admin);
        String branch = read(
                post("/api/organizations", Map.of("name", "東西物産 名古屋 " + run, "companyId", company), admin), "$.id");
        String quiet = read(post("/api/customer-companies", Map.of("name", "南北商事 " + run), admin), "$.id");
        assertThat(post(
                        "/api/contracts",
                        Map.of("serviceId", catalogService, "organizationId", branch, "startsOn", "2000-01-01"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post(
                        "/api/contracts",
                        Map.of("serviceId", catalogService, "companyId", quiet, "startsOn", "2000-01-01"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        String west = read(post("/api/customer-companies", Map.of("name", "西部電機 " + run), admin), "$.id");
        assertThat(post(
                        "/api/contracts",
                        Map.of("serviceId", catalogService, "companyId", west, "startsOn", "2000-01-01"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(put(
                        "/api/customer-companies/" + west + "/maintenance-windows",
                        Map.of("windows", List.of(window("SUNDAY", "22:00", "02:00"))),
                        admin))
                .hasStatusOk();
        assertThat(put(uri(), Map.of("windows", List.of(window("TUESDAY", "01:00", "05:00"))), admin))
                .hasStatusOk();
        String change = submit();
        assertThat(put("/api/requests/" + change + "/services", Map.of("serviceIds", List.of(catalogService)), agent))
                .hasStatusOk();

        assertThat(get("/api/requests/" + change + "/maintenance-windows", agent))
                .bodyJson()
                .isLenientlyEqualTo("""
                        [{"name": "%s", "windows": [{"day": "TUESDAY"}], "fits": null},
                         {"name": "西部電機 %s", "windows": [{"day": "SUNDAY"}], "fits": null}]
                        """.formatted(companyName, run));
        assertThat(JsonPath.<List<String>>read(
                        body(get("/api/requests/" + change + "/maintenance-windows", agent)), "$[*].name"))
                .containsExactly(companyName, "西部電機 " + run);

        plan(change, "2099-12-28T16:30:00Z", "2099-12-28T20:00:00Z");
        assertThat(JsonPath.<Boolean>read(
                        body(get("/api/requests/" + change + "/maintenance-windows", agent)), "$[0].fits"))
                .isTrue();
        plan(change, "2099-12-28T15:59:00Z", "2099-12-28T17:00:00Z");
        assertThat(JsonPath.<Boolean>read(
                        body(get("/api/requests/" + change + "/maintenance-windows", agent)), "$[0].fits"))
                .isFalse();
        assertThat(get("/api/requests/" + change + "/maintenance-windows", alice))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-404", value = "変更の影響を受ける会社のメンテナンスの時間帯は、エージェントには、自分が扱うサービスのお客様の会社の分だけを見せる")
    void anAgentSeesOnlyTheWindowsOfTheCompaniesTheirServicesServe() {
        String limitedEmail = "window.limited." + run + "@example.com";
        RequestPostProcessor limited = signedIn(limitedEmail, "限られた担当者", "AGENT");
        jdbc.sql("DELETE FROM department_members m USING users u WHERE u.id = m.user_id AND u.email = :email")
                .param("email", limitedEmail)
                .update();
        String catalogService = createService("基幹網 " + run, "TIER_1", admin);
        String outside = read(post("/api/customer-companies", Map.of("name", "西部電機 " + run), admin), "$.id");
        assertThat(post("/api/organizations", Map.of("name", "東西物産 本社 " + run, "companyId", company), admin))
                .hasStatus(HttpStatus.CREATED);
        for (String party : List.of(company, outside)) {
            assertThat(post(
                            "/api/contracts",
                            Map.of("serviceId", catalogService, "companyId", party, "startsOn", "2000-01-01"),
                            admin))
                    .hasStatus(HttpStatus.CREATED);
            assertThat(put(
                            "/api/customer-companies/" + party + "/maintenance-windows",
                            Map.of("windows", List.of(window("SUNDAY", "22:00", "02:00"))),
                            admin))
                    .hasStatusOk();
        }
        handOnlyTo(itService, List.of(limitedEmail), admin);
        assertThat(post(
                        "/api/contracts",
                        Map.of("serviceId", serviceIdOf(itService), "companyId", company, "startsOn", "2000-01-01"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        String change = submit();
        assertThat(put("/api/requests/" + change + "/services", Map.of("serviceIds", List.of(catalogService)), admin))
                .hasStatusOk();

        assertThat(readAll(get("/api/requests/" + change + "/maintenance-windows", limited), "$[*].name"))
                .containsExactly(companyName);
        assertThat(readAll(get("/api/requests/" + change + "/maintenance-windows", admin), "$[*].name"))
                .containsExactly(companyName, "西部電機 " + run);
    }

    private void plan(String change, String start, String end) {
        assertThat(put(
                        "/api/requests/" + change + "/change-record",
                        Map.of(
                                "type",
                                "NORMAL",
                                "rollbackPlan",
                                "",
                                "plan",
                                Map.of(
                                        "risk",
                                        "LOW",
                                        "start",
                                        Instant.parse(start).toString(),
                                        "end",
                                        end)),
                        agent))
                .hasStatusOk();
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/services/" + itService + "/requests",
                Map.of("requestTypeId", typeId, "summary", "回線を切り替える", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private String uri() {
        return "/api/customer-companies/" + company + "/maintenance-windows";
    }

    private static Map<String, String> window(String day, String start, String end) {
        return Map.of("day", day, "start", start, "end", end);
    }
}
