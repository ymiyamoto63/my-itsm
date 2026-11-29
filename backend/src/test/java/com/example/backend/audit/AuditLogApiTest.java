package com.example.backend.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class AuditLogApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private String adminId = "";
    private String run = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet() + "x" + System.nanoTime();
        String email = "audit.admin" + run + "@example.com";
        admin = signedIn(email, "監査 管理者", "ADMIN");
        adminId = idOf(email);
    }

    @Test
    void userAdministrationIsRecordedWithWhatChanged() {
        String email = "audited" + run + "@example.com";
        MvcTestResult invited =
                post("/api/users", Map.of("email", email, "displayName", "監査 一郎", "role", "CUSTOMER"), admin);
        String userId = read(invited, "$.user.id");
        Map<String, Object> update = Map.of("displayName", "監査 次郎", "role", "AGENT", "active", false);
        put("/api/users/" + userId, update, admin);
        put("/api/users/" + userId, update, admin);
        put("/api/settings/sign-up", Map.of("open", true), admin);
        put("/api/settings/sign-up", Map.of("open", true), admin);
        put("/api/settings/sign-up", Map.of("open", false), admin);

        assertThat(entries("USERS"))
                .containsExactly(
                        Map.of(
                                "action", "SIGN_UP_CHANGED",
                                "subject", "",
                                "changes", List.of(change("customerSignUp", "true", "false"))),
                        Map.of(
                                "action", "SIGN_UP_CHANGED",
                                "subject", "",
                                "changes", List.of(change("customerSignUp", "false", "true"))),
                        Map.of(
                                "action",
                                "ACCOUNT_CHANGED",
                                "subject",
                                "監査 次郎 <" + email + ">",
                                "changes",
                                List.of(
                                        change("displayName", "監査 一郎", "監査 次郎"),
                                        change("role", "CUSTOMER", "AGENT"),
                                        change("active", "true", "false"))),
                        Map.of(
                                "action",
                                "USER_INVITED",
                                "subject",
                                "監査 一郎 <" + email + ">",
                                "changes",
                                List.of(change("role", "", "CUSTOMER"))));
        assertThat(entries("PROJECTS")).isEmpty();
    }

    @Test
    void projectSettingsAreRecordedWithWhatChanged() {
        String key = "AU" + RUNS.incrementAndGet() + "X";
        String project = "/api/projects/" + key;
        post("/api/projects", Map.of("key", key, "name", "監査", "description", ""), admin);
        Map<String, Object> details = Map.of("name", "監査の窓口", "description", "");
        put(project, details, admin);
        put(project, details, admin);
        Map<String, Object> portal = Map.of("greeting", "ようこそ", "color", "GREEN");
        put(project + "/portal", portal, admin);
        put(project + "/portal", portal, admin);
        Map<String, Object> calendar = Map.of(
                "timeZone", "Europe/London",
                "workingHours", List.of(Map.of("day", "MONDAY", "start", "09:00", "end", "17:00")),
                "holidays", List.of(Map.of("date", "2026-12-25", "name", "クリスマス")));
        put(project + "/calendar", calendar, admin);
        put(project + "/calendar", calendar, admin);
        String typeId = read(post(project + "/request-types", requestType("質問", List.of("内容")), admin), "$.id");
        String fieldId = read(get(project + "/request-types/" + typeId, admin), "$.fields[0].id");
        Map<String, Object> changedType = typeWith("お問い合わせ", List.of(fieldWithId(fieldId, "内容"), field("連絡先")));
        String addedId = read(put(project + "/request-types/" + typeId, changedType, admin), "$.fields[1].id");
        put(
                project + "/request-types/" + typeId,
                typeWith("お問い合わせ", List.of(fieldWithId(fieldId, "内容"), fieldWithId(addedId, "連絡先"))),
                admin);
        String otherId = read(post(project + "/request-types", requestType("その他", List.of()), admin), "$.id");
        String address = "audit" + run + "@support.example.com";
        put(project + "/email-channel", Map.of("address", address, "requestTypeId", typeId), admin);
        put(project + "/email-channel", Map.of("address", address, "requestTypeId", typeId), admin);
        put(project + "/email-channel", Map.of("address", address, "requestTypeId", otherId), admin);
        delete(project + "/email-channel", admin);
        delete(project + "/email-channel", admin);
        delete(project + "/request-types/" + otherId, admin);

        assertThat(entries("PROJECTS"))
                .containsExactly(
                        Map.of("action", "REQUEST_TYPE_DELETED", "subject", key + " / その他", "changes", List.of()),
                        Map.of(
                                "action",
                                "EMAIL_CHANNEL_DELETED",
                                "subject",
                                key,
                                "changes",
                                List.of(change("address", address, ""))),
                        Map.of(
                                "action",
                                "EMAIL_CHANNEL_CHANGED",
                                "subject",
                                key,
                                "changes",
                                List.of(change("requestType", "お問い合わせ", "その他"))),
                        Map.of(
                                "action",
                                "EMAIL_CHANNEL_CHANGED",
                                "subject",
                                key,
                                "changes",
                                List.of(change("address", "", address), change("requestType", "", "お問い合わせ"))),
                        Map.of("action", "REQUEST_TYPE_CREATED", "subject", key + " / その他", "changes", List.of()),
                        Map.of(
                                "action",
                                "REQUEST_TYPE_CHANGED",
                                "subject",
                                key + " / お問い合わせ",
                                "changes",
                                List.of(
                                        change("name", "質問", "お問い合わせ"),
                                        change("workCategory", "SERVICE_REQUEST", "INCIDENT"),
                                        change("fields", "内容", "内容, 連絡先"))),
                        Map.of("action", "REQUEST_TYPE_CREATED", "subject", key + " / 質問", "changes", List.of()),
                        Map.of(
                                "action",
                                "CALENDAR_CHANGED",
                                "subject",
                                key,
                                "changes",
                                List.of(change("zone", "Asia/Tokyo", "Europe/London"), change("holidays", "0", "1"))),
                        Map.of(
                                "action",
                                "PORTAL_CHANGED",
                                "subject",
                                key,
                                "changes",
                                List.of(change("greeting", "", "ようこそ"), change("color", "BLUE", "GREEN"))),
                        Map.of(
                                "action",
                                "PROJECT_DETAILS_CHANGED",
                                "subject",
                                key,
                                "changes",
                                List.of(change("name", "監査", "監査の窓口"))),
                        Map.of(
                                "action",
                                "PROJECT_CREATED",
                                "subject",
                                key,
                                "changes",
                                List.of(change("name", "", "監査"))));
        assertThat(entries("USERS")).isEmpty();
    }

    @Test
    void workingHoursAloneAreRecordedWithoutDetails() {
        String key = "AH" + RUNS.incrementAndGet() + "X";
        post("/api/projects", Map.of("key", key, "name", "営業時間", "description", ""), admin);
        put(
                "/api/projects/" + key + "/calendar",
                Map.of(
                        "timeZone", "Asia/Tokyo",
                        "workingHours", List.of(Map.of("day", "MONDAY", "start", "09:00", "end", "17:00")),
                        "holidays", List.of()),
                admin);

        assertThat(entries("PROJECTS"))
                .first()
                .isEqualTo(Map.of("action", "CALENDAR_CHANGED", "subject", key, "changes", List.of()));
    }

    @Test
    void theWholeLogListsEveryArea() {
        put("/api/settings/sign-up", Map.of("open", true), admin);
        put("/api/settings/sign-up", Map.of("open", false), admin);
        String key = "AW" + RUNS.incrementAndGet() + "X";
        post("/api/projects", Map.of("key", key, "name", "全体", "description", ""), admin);

        MvcTestResult all = get("/api/audit-log", admin);

        assertThat(all).hasStatusOk();
        assertThat(JsonPath.<List<String>>read(body(all), "$.entries[0:3].action"))
                .containsExactly("PROJECT_CREATED", "SIGN_UP_CHANGED", "SIGN_UP_CHANGED");
        assertThat(JsonPath.<String>read(body(all), "$.entries[0].actor.displayName"))
                .isEqualTo("監査 管理者");
    }

    @Test
    void olderEntriesComeInPages() {
        for (int i = 0; i < 26; i++) {
            put("/api/settings/sign-up", Map.of("open", true), admin);
            put("/api/settings/sign-up", Map.of("open", false), admin);
        }

        MvcTestResult first = get("/api/audit-log?area=USERS", admin);
        List<String> firstIds = readAll(first, "$.entries[*].id");
        String next = read(first, "$.next");
        MvcTestResult second = get("/api/audit-log?area=USERS&before=" + next, admin);

        assertThat(firstIds).hasSize(50).endsWith(next);
        assertThat(readAll(second, "$.entries[*].id")).isNotEmpty().doesNotContainAnyElementsOf(firstIds);
        assertThat(JsonPath.<String>read(body(second), "$.entries[0].actor.id")).isEqualTo(adminId);
    }

    @Test
    void onlyAdminsReadTheLog() {
        RequestPostProcessor agent = signedIn("audit.agent@example.com", "担当者", "AGENT");

        assertThat(get("/api/audit-log", agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/audit-log", anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/audit-log?area=NOWHERE", admin)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private List<Map<String, Object>> entries(String area) {
        List<Map<String, Object>> mine = JsonPath.read(
                body(get("/api/audit-log?area=" + area, admin)),
                "$.entries[?(@.actor.id == '" + adminId + "')]['action','subject','changes']");
        return mine;
    }

    private static Map<String, String> change(String field, String before, String after) {
        return Map.of("field", field, "before", before, "after", after);
    }

    private static Map<String, Object> requestType(String name, List<String> labels) {
        return Map.of(
                "name",
                name,
                "description",
                "",
                "workCategory",
                "SERVICE_REQUEST",
                "fields",
                labels.stream().map(AuditLogApiTest::field).toList());
    }

    private static Map<String, Object> field(String label) {
        return Map.of("label", label, "kind", "SHORT_TEXT", "required", true, "options", List.of());
    }

    private static Map<String, Object> typeWith(String name, List<Map<String, Object>> fields) {
        return Map.of("name", name, "description", "", "workCategory", "INCIDENT", "fields", fields);
    }

    private static Map<String, Object> fieldWithId(String id, String label) {
        return Map.of("id", id, "label", label, "kind", "SHORT_TEXT", "required", true, "options", List.of());
    }

    private static String body(MvcTestResult result) {
        return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }
}
