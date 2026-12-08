package com.example.backend.platform.department;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class DepartmentApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor lead;
    private RequestPostProcessor customer;
    private String run = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("department.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("department.agent@example.com", "所属 花子", "AGENT");
        lead = signedIn("department.lead@example.com", "責任 太郎", "AGENT");
        customer = signedIn("department.customer@example.com", "顧客", "CUSTOMER");
        run = String.valueOf(RUNS.incrementAndGet());
    }

    @Test
    void adminsKeepDepartmentsWithMembersInRoles() {
        String agentId = idOf("department.agent@example.com");
        MvcTestResult created = save(null, " ネットワーク部 " + run, List.of(member(agentId, "CONTRACT")), admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String id = read(created, "$.id");

        assertThat(get("/api/departments/" + id, agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of(
                        "name",
                        "ネットワーク部 " + run,
                        "members",
                        List.of(Map.of("id", agentId, "displayName", "所属 花子", "role", "CONTRACT")))));
        assertThat(save(id, "改名した部 " + run, List.of(), admin)).hasStatusOk();
        assertThat(readAll(get("/api/departments", agent), "$[*].name")).contains("改名した部 " + run);

        assertThat(get("/api/audit-log?area=USERS", admin))
                .bodyJson()
                .extractingPath("$.entries[*].action")
                .asArray()
                .contains("DEPARTMENT_CREATED", "DEPARTMENT_CHANGED");
        assertThat(delete("/api/departments/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get("/api/departments/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void changesToDepartmentsAreRecordedWithTheMembersOfEachRole() {
        String agentId = idOf("department.agent@example.com");
        String leadId = idOf("department.lead@example.com");
        String name = "監査の部 " + run;
        String id = read(save(null, name, List.of(member(agentId, "CONTRACT")), admin), "$.id");
        assertThat(save(id, name, List.of(member(agentId, "LEAD"), member(leadId, "REGULAR")), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.members[*].role")
                .asArray()
                .containsExactlyInAnyOrder("LEAD", "REGULAR");
        assertThat(save(id, name, List.of(member(agentId, "LEAD"), member(leadId, "REGULAR")), admin))
                .hasStatusOk();
        assertThat(delete("/api/departments/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);

        List<Map<String, Object>> entries = JsonPath.read(
                body(get("/api/audit-log?area=USERS", admin)),
                "$.entries[?(@.subject == '" + name + "')]['action','changes']");
        assertThat(entries)
                .containsExactly(
                        Map.of("action", "DEPARTMENT_DELETED", "changes", List.of()),
                        Map.of(
                                "action",
                                "DEPARTMENT_CHANGED",
                                "changes",
                                List.of(
                                        change("departmentLeads", "", "所属 花子"),
                                        change("departmentRegulars", "", "責任 太郎"),
                                        change("departmentContractors", "所属 花子", ""))),
                        Map.of(
                                "action",
                                "DEPARTMENT_CREATED",
                                "changes",
                                List.of(change("name", "", name), change("departmentContractors", "", "所属 花子"))));
    }

    @Test
    void customersCannotJoinADepartmentLater() {
        String id = read(save(null, "あとから " + run, List.of(), admin), "$.id");
        assertThat(save(id, "あとから " + run, List.of(member(idOf("department.customer@example.com"), "REGULAR")), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void itServicesNeedADepartmentThatExists() {
        assertThat(post(
                        "/api/services",
                        Map.of(
                                "key",
                                "DN" + run,
                                "name",
                                "部の無い窓口",
                                "description",
                                "",
                                "departmentId",
                                UUID.randomUUID().toString()),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    private static Map<String, String> change(String field, String before, String after) {
        return Map.of("field", field, "before", before, "after", after);
    }

    @Test
    void leadsChangeTheMembersOfTheirOwnDepartmentOnly() {
        String leadId = idOf("department.lead@example.com");
        String agentId = idOf("department.agent@example.com");
        String led = read(save(null, "責任の部 " + run, List.of(member(leadId, "LEAD")), admin), "$.id");
        String other = read(save(null, "ほかの部 " + run, List.of(member(agentId, "REGULAR")), admin), "$.id");

        List<Map<String, String>> both = List.of(member(leadId, "LEAD"), member(agentId, "REGULAR"));
        assertThat(save(led, "責任の部 " + run, both, lead)).hasStatusOk();
        assertThat(save(led, "改名 " + run, both, lead)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(save(other, "ほかの部 " + run, both, lead)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(save(led, "責任の部 " + run, both, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(save(null, "新しい部 " + run, List.of(), lead)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete("/api/departments/" + led, lead)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/departments", customer)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void membersAreStaffListedOnce() {
        String agentId = idOf("department.agent@example.com");
        assertThat(save(null, "部 " + run, List.of(member(idOf("department.customer@example.com"), "REGULAR")), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(save(null, "部 " + run, List.of(member(agentId, "REGULAR"), member(agentId, "LEAD")), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(save(null, "部 " + run, List.of(member(agentId, "BOSS")), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(save(null, "部 " + run, List.of(), admin)).hasStatus(HttpStatus.CREATED);
        assertThat(save(null, "部 " + run, List.of(), admin)).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void onlyMembersOfTheDepartmentHandleItsItServices() {
        String owning = read(save(null, "担当の部 " + run, List.of(), admin), "$.id");
        String key = "DP" + run;
        assertThat(post(
                        "/api/services",
                        Map.of("key", key, "name", "部の窓口", "description", "", "departmentId", owning),
                        admin))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .extractingPath("$.departmentId")
                .isEqualTo(owning);
        assertThat(readAll(get("/api/services", agent), "$[*].key")).doesNotContain(key);

        String agentId = idOf("department.agent@example.com");
        assertThat(save(owning, "担当の部 " + run, List.of(member(agentId, "CONTRACT")), admin))
                .hasStatusOk();
        assertThat(readAll(get("/api/services", agent), "$[*].key")).contains(key);
        assertThat(delete("/api/departments/" + owning, admin)).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void theLeadsOfTheSystemDepartmentAreTheAdmins() {
        String system = readAll(get("/api/departments", admin), "$[?(@.administersSystem == true)].id")
                .getFirst();
        MvcTestResult current = get("/api/departments/" + system, admin);
        List<String> ids = readAll(current, "$.members[*].id");
        List<String> roles = readAll(current, "$.members[*].role");
        List<Map<String, String>> kept = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            if (roles.get(i).equals("LEAD")) {
                kept.add(member(ids.get(i), roles.get(i)));
            }
        }
        String email = "department.system" + run + "@example.com";
        signedIn(email, "システム 担当", "AGENT");
        String promoted = idOf(email);
        List<Map<String, String>> withLead = new ArrayList<>(kept);
        withLead.add(member(promoted, "LEAD"));
        String name = read(get("/api/departments/" + system, admin), "$.name");

        assertThat(save(system, name, withLead, admin)).hasStatusOk();
        assertThat(roleOf(email)).isEqualTo("ADMIN");
        assertThat(put("/api/users/" + promoted, Map.of("displayName", "x", "role", "AGENT", "active", true), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        List<Map<String, String>> contracted = new ArrayList<>(kept);
        contracted.add(member(promoted, "CONTRACT"));
        assertThat(save(system, name, contracted, admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(save(system, name, List.of(member(promoted, "REGULAR")), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(delete("/api/departments/" + system, admin)).hasStatus(HttpStatus.CONFLICT);

        List<Map<String, String>> withRegular = new ArrayList<>(kept);
        withRegular.add(member(promoted, "REGULAR"));
        if (!roles.contains("LEAD")) {
            withRegular.add(member(idOf("department.admin@example.com"), "LEAD"));
        }
        assertThat(save(system, name, withRegular, admin)).hasStatusOk();
        assertThat(roleOf(email)).isEqualTo("AGENT");
        assertThat(post("/api/users", Map.of("email", "x" + email, "displayName", "x", "role", "ADMIN"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    private String roleOf(String email) {
        return readAll(get("/api/users?q=" + email, admin), "$[*].role").getFirst();
    }

    private static Map<String, String> member(String userId, String role) {
        return Map.of("userId", userId, "role", role);
    }

    private MvcTestResult save(
            @Nullable String id, String name, List<Map<String, String>> members, RequestPostProcessor as) {
        Map<String, Object> body = Map.of("name", name, "members", members);
        return id == null ? post("/api/departments", body, as) : put("/api/departments/" + id, body, as);
    }

    private MvcTestResult savePortal(
            String id, String name, List<Map<String, String>> members, String portalUrl, RequestPostProcessor as) {
        return put("/api/departments/" + id, Map.of("name", name, "members", members, "portalUrl", portalUrl), as);
    }

    @Test
    void adminsAndLeadsOfTheDepartmentKeepOnePortalUrl() {
        String leadId = idOf("department.lead@example.com");
        String agentId = idOf("department.agent@example.com");
        String name = "ポータルの部 " + run;
        List<Map<String, String>> members = List.of(member(leadId, "LEAD"), member(agentId, "REGULAR"));
        String id = read(save(null, name, members, admin), "$.id");
        assertThat(read(get("/api/departments/" + id, agent), "$.portalUrl")).isNull();

        assertThat(savePortal(id, name, members, " https://portal.example.com/net ", lead))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.portalUrl")
                .isEqualTo("https://portal.example.com/net");
        assertThat(readAll(get("/api/departments", agent), "$[?(@.id == '" + id + "')].portalUrl"))
                .containsExactly("https://portal.example.com/net");
        assertThat(savePortal(id, name, members, "http://intra.example.com/", admin))
                .hasStatusOk();
        assertThat(savePortal(id, name, members, "https://other.example.com/", agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(read(get("/api/departments/" + id, admin), "$.portalUrl")).isEqualTo("http://intra.example.com/");

        String other = read(save(null, "ほかのポータル " + run, List.of(), admin), "$.id");
        assertThat(savePortal(other, "ほかのポータル " + run, List.of(), "https://x.example.com/", lead))
                .hasStatus(HttpStatus.FORBIDDEN);

        assertThat(savePortal(id, name, members, "", lead))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.portalUrl")
                .isNull();
        assertThat(JsonPath.<List<Map<String, Object>>>read(
                        body(get("/api/audit-log?area=USERS", admin)),
                        "$.entries[?(@.subject == '" + name + "')].changes[*]"))
                .contains(Map.of(
                        "field", "departmentPortalUrl", "before", "", "after", "https://portal.example.com/net"));
    }

    @Test
    void customersOfAServiceSeeOnlyThePortalUrlOfItsDepartment() {
        String name = "お客様のポータル " + run;
        String owning = read(save(null, name, List.of(), admin), "$.id");
        assertThat(savePortal(owning, name, List.of(), "https://dept-portal.example.com/", admin))
                .hasStatusOk();
        String key = "CP" + run;
        assertThat(post(
                        "/api/services",
                        Map.of("key", key, "name", "ポータルのある窓口", "description", "", "departmentId", owning),
                        admin))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .extractingPath("$.departmentPortalUrl")
                .isEqualTo("https://dept-portal.example.com/");
        assertThat(get("/api/services/" + key, customer)).hasStatus(HttpStatus.NOT_FOUND);

        openPortalOnlyTo(key, List.of("department.customer@example.com"), List.of(), admin);
        assertThat(get("/api/services/" + key, customer))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"departmentId": null, "departmentPortalUrl": "https://dept-portal.example.com/"}
                        """);
        assertThat(readAll(get("/api/services", customer), "$[?(@.key == '" + key + "')].departmentPortalUrl"))
                .containsExactly("https://dept-portal.example.com/");
        assertThat(get("/api/departments/" + owning, customer)).hasStatus(HttpStatus.FORBIDDEN);

        assertThat(savePortal(owning, name, List.of(), "", admin)).hasStatusOk();
        assertThat(read(get("/api/services/" + key, customer), "$.departmentPortalUrl"))
                .isNull();
    }

    @Test
    void portalUrlsAreWebAddresses() {
        String name = "検証の部 " + run;
        String id = read(save(null, name, List.of(), admin), "$.id");
        for (String url : List.of(
                "javascript:alert(1)",
                "ftp://files.example.com/",
                "portal.example.com",
                "https:///no-host",
                "https://user:secret@portal.example.com/",
                "https://portal.example.com/" + "a".repeat(2000))) {
            assertThat(savePortal(id, name, List.of(), url, admin)).as(url).hasStatus(HttpStatus.BAD_REQUEST);
        }
        assertThat(post(
                        "/api/departments",
                        Map.of("name", "最初から " + run, "members", List.of(), "portalUrl", "https://first.example.com/"),
                        admin))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .extractingPath("$.portalUrl")
                .isEqualTo("https://first.example.com/");
    }

    @Test
    void newDepartmentGetsTheDefaultCalendar() {
        assertThat(get("/api/departments/" + createDepartment() + "/calendar", admin))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"timeZone": "Asia/Tokyo",
                         "workingHours": [
                           {"day": "MONDAY", "start": "09:00:00", "end": "18:00:00"},
                           {"day": "TUESDAY", "start": "09:00:00", "end": "18:00:00"},
                           {"day": "WEDNESDAY", "start": "09:00:00", "end": "18:00:00"},
                           {"day": "THURSDAY", "start": "09:00:00", "end": "18:00:00"},
                           {"day": "FRIDAY", "start": "09:00:00", "end": "18:00:00"}],
                         "holidays": []}
                        """);
    }

    @Test
    void adminReplacesTheCalendar() {
        String uri = "/api/departments/" + createDepartment() + "/calendar";
        Map<String, Object> calendar = Map.of(
                "timeZone", "Europe/London",
                "workingHours",
                        List.of(workingDay("SATURDAY", "10:00", "14:30"), workingDay("MONDAY", "08:00", "16:00")),
                "holidays", List.of(holiday("2026-12-25", "クリスマス")));

        String expected = """
                {"timeZone": "Europe/London",
                 "workingHours": [
                   {"day": "MONDAY", "start": "08:00:00", "end": "16:00:00"},
                   {"day": "SATURDAY", "start": "10:00:00", "end": "14:30:00"}],
                 "holidays": [{"date": "2026-12-25", "name": "クリスマス"}]}
                """;

        assertThat(put(uri, calendar, admin)).hasStatusOk().bodyJson().isStrictlyEqualTo(expected);
        assertThat(get(uri, admin)).bodyJson().isStrictlyEqualTo(expected);
    }

    @Test
    void invalidCalendarsAreRejected() {
        String uri = "/api/departments/" + createDepartment() + "/calendar";
        List<Object> monday = List.of(workingDay("MONDAY", "09:00", "18:00"));

        assertThat(put(uri, calendar("Mars/Olympus", monday), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(uri, calendar("Asia/Tokyo", List.of()), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(uri, calendar("Asia/Tokyo", List.of(workingDay("MONDAY", "18:00", "09:00"))), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(uri, Map.of("timeZone", "Asia/Tokyo"), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(uri, admin))
                .bodyJson()
                .extractingPath("$.workingHours.length()")
                .isEqualTo(5);
    }

    @Test
    void staffSeeTheCalendarAndOnlyAdminsAndLeadsChangeIt() {
        String uri = "/api/departments/" + createDepartment() + "/calendar";

        assertThat(get(uri, agent)).hasStatusOk();
        assertThat(put(uri, calendar("Asia/Tokyo", List.of(workingDay("MONDAY", "09:00", "18:00"))), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/departments/" + UUID.randomUUID() + "/calendar", admin))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    private static Map<String, Object> calendar(String timeZone, List<Object> workingHours) {
        return Map.of("timeZone", timeZone, "workingHours", workingHours, "holidays", List.of());
    }

    private static Map<String, Object> workingDay(String day, String start, String end) {
        return Map.of("day", day, "start", start, "end", end);
    }

    private static Map<String, Object> holiday(String date, String name) {
        return Map.of("date", date, "name", name);
    }

    private String createDepartment() {
        return JsonPath.read(
                body(post(
                        "/api/departments",
                        Map.of("name", "営業時間の部 " + run + " " + UUID.randomUUID(), "members", List.of()),
                        admin)),
                "$.id");
    }
}
