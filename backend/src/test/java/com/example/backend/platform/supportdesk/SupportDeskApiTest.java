package com.example.backend.platform.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.platform.supportdesk.domain.RequestTypeDraft;
import com.jayway.jsonpath.JsonPath;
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

class SupportDeskApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;

    @BeforeEach
    void signIn() {
        admin = signedIn("supportdesk.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("supportdesk.agent@example.com", "担当者", "AGENT");
    }

    @Test
    void adminCreatesAndListsSupportDesks() {
        String key = newKey();

        assertThat(post("/api/support-desks", supportDesk(key, "IT サポート"), admin))
                .hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "/api/support-desks/" + key);
        assertThat(mvc.get().uri("/api/support-desks").with(agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[?(@.key == '" + key + "')].name")
                .asArray()
                .containsExactly("IT サポート");
        assertThat(put("/api/support-desks/" + key, Map.of("name", "IT サポート窓口", "description", "改名"), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.name")
                .isEqualTo("IT サポート窓口");
        assertThat(mvc.get().uri("/api/support-desks/" + key).with(agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.description")
                .isEqualTo("改名");
    }

    @Test
    void onlyAdminsChangeSupportDesks() {
        String key = newKey();

        assertThat(post("/api/support-desks", supportDesk(key, "x"), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/support-desks/" + key).with(admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void supportDeskKeyMustBeUppercaseAndUnique() {
        String key = newKey();

        assertThat(post("/api/support-desks", supportDesk("it", "x"), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/support-desks", supportDesk(key, "x"), admin)).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/support-desks", supportDesk(key, "y"), admin)).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void missingFieldsAreRejected() {
        assertThat(post("/api/support-desks", Map.of("key", newKey()), admin)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void requestTypeFieldsCanBeAddedReorderedAndRemoved() {
        String key = createSupportDesk();
        String types = "/api/support-desks/" + key + "/request-types";

        MvcTestResult created = post(
                types,
                requestType(
                        "アカウント申請",
                        List.of(
                                field(null, "理由", "LONG_TEXT", List.of()),
                                field(null, "システム", "SELECT", List.of("メール", "Wiki")))),
                admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String id = read(created, "$.id");
        String reasonId = read(created, "$.fields[0].id");
        String systemId = read(created, "$.fields[1].id");
        assertThat(mvc.get().uri(types + "/" + id).with(agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.fields[*].label")
                .asArray()
                .containsExactly("理由", "システム");

        MvcTestResult updated = put(
                types + "/" + id,
                requestType(
                        "アカウント申請",
                        List.of(
                                field(systemId, "対象システム", "SELECT", List.of("メール")),
                                field(null, "期限", "SHORT_TEXT", List.of()))),
                admin);

        assertThat(updated).hasStatusOk();
        assertThat(updated)
                .bodyJson()
                .extractingPath("$.fields[*].label")
                .asArray()
                .containsExactly("対象システム", "期限");
        assertThat(updated).bodyJson().extractingPath("$.fields[0].id").isEqualTo(systemId);
        assertThat(updated)
                .bodyJson()
                .extractingPath("$.fields[*].id")
                .asArray()
                .doesNotContain(reasonId);

        assertThat(mvc.delete().uri(types + "/" + id).with(admin).with(csrf())).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri(types + "/" + id).with(admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void requestTypesAreListedInCreationOrder() {
        String key = createSupportDesk();
        String types = "/api/support-desks/" + key + "/request-types";
        post(types, requestType("B の依頼", List.of()), admin);
        post(types, requestType("A の依頼", List.of()), admin);

        assertThat(mvc.get().uri(types).with(agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[*].name")
                .asArray()
                .containsExactly("B の依頼", "A の依頼");
    }

    @Test
    void requestTypesCarryAGroupAndItsChangeIsAudited() {
        String key = createSupportDesk();
        String types = "/api/support-desks/" + key + "/request-types";
        String id = read(post(types, grouped("PC の故障", " ハードウェア "), admin), "$.id");
        post(types, requestType("相談", List.of()), admin);

        assertThat(readAll(get(types, agent), "$[*].group")).containsExactly("ハードウェア", "");
        assertThat(post(types, grouped("長い", "あ".repeat(RequestTypeDraft.GROUP_LIMIT + 1)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(types + "/" + id, grouped("PC の故障", "あ".repeat(RequestTypeDraft.GROUP_LIMIT)), admin))
                .hasStatusOk();
        assertThat(put(types + "/" + id, grouped("PC の故障", "機器"), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.group")
                .isEqualTo("機器");

        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(get("/api/audit-log?area=SUPPORT_DESKS", admin)),
                        "$.entries[?(@.subject == '" + key
                                + " / PC の故障' && @.action == 'REQUEST_TYPE_CHANGED')].changes[0]"))
                .containsExactly(
                        Map.of("field", "group", "before", "あ".repeat(RequestTypeDraft.GROUP_LIMIT), "after", "機器"),
                        Map.of(
                                "field",
                                "group",
                                "before",
                                "ハードウェア",
                                "after",
                                "あ".repeat(RequestTypeDraft.GROUP_LIMIT)));
    }

    @Test
    void selectFieldNeedsOptions() {
        String key = createSupportDesk();

        assertThat(post(
                        "/api/support-desks/" + key + "/request-types",
                        requestType("x", List.of(field(null, "種類", "SELECT", List.of()))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void duplicateRequestTypeNameConflicts() {
        String key = createSupportDesk();
        String types = "/api/support-desks/" + key + "/request-types";

        assertThat(post(types, requestType("同じ名前", List.of()), admin)).hasStatus(HttpStatus.CREATED);
        assertThat(post(types, requestType("同じ名前", List.of()), admin)).hasStatus(HttpStatus.CONFLICT);

        String other = read(post(types, requestType("別の名前", List.of()), admin), "$.id");
        assertThat(put(types + "/" + other, requestType("同じ名前", List.of()), admin))
                .hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void agentsCannotChangeRequestTypes() {
        String key = createSupportDesk();

        assertThat(post("/api/support-desks/" + key + "/request-types", requestType("x", List.of()), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void newSupportDeskGetsTheDefaultCalendar() {
        String key = createSupportDesk();

        assertThat(get("/api/support-desks/" + key + "/calendar", admin))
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
        String key = createSupportDesk();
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

        assertThat(put("/api/support-desks/" + key + "/calendar", calendar, admin))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo(expected);
        assertThat(get("/api/support-desks/" + key + "/calendar", admin))
                .bodyJson()
                .isStrictlyEqualTo(expected);
    }

    @Test
    void invalidCalendarsAreRejected() {
        String uri = "/api/support-desks/" + createSupportDesk() + "/calendar";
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
    void onlyAdminsSeeAndChangeTheCalendar() {
        String uri = "/api/support-desks/" + createSupportDesk() + "/calendar";

        assertThat(get(uri, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(uri, calendar("Asia/Tokyo", List.of(workingDay("MONDAY", "09:00", "18:00"))), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/support-desks/NOPE/calendar", admin)).hasStatus(HttpStatus.NOT_FOUND);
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

    @Test
    void adminSetsThePortalGreetingAndColorWithoutTouchingTheDetails() {
        String key = createSupportDesk();

        assertThat(read(get("/api/support-desks/" + key, agent), "$.portal.color"))
                .isEqualTo("BLUE");
        assertThat(read(get("/api/support-desks/" + key, agent), "$.portal.greeting"))
                .isEmpty();
        MvcTestResult updated =
                put("/api/support-desks/" + key + "/portal", Map.of("greeting", " 困ったらここから ", "color", "TEAL"), admin);
        assertThat(read(updated, "$.portal.greeting")).isEqualTo("困ったらここから");
        assertThat(read(updated, "$.name")).isEqualTo("テスト");
        assertThat(put("/api/support-desks/" + key, Map.of("name", "改名", "description", ""), admin))
                .hasStatusOk();
        assertThat(read(get("/api/support-desks/" + key, agent), "$.portal.color"))
                .isEqualTo("TEAL");
        assertThat(put("/api/support-desks/" + key + "/portal", Map.of("greeting", "", "color", "BLACK"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        "/api/support-desks/" + key + "/portal",
                        Map.of("greeting", "あ".repeat(1001), "color", "TEAL"),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/support-desks/" + key + "/portal", Map.of("greeting", "", "color", "TEAL"), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/support-desks/NOPE/portal", Map.of("greeting", "", "color", "TEAL"), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aFieldIsShownOnlyForAnOptionOfAnEarlierSelectField() {
        String key = createSupportDesk();
        Map<String, Object> version = field(null, "macOS のバージョン", "SHORT_TEXT", List.of());
        version.put("shownWhen", Map.of("field", 0, "option", "Mac"));
        MvcTestResult created = post(
                "/api/support-desks/" + key + "/request-types",
                requestType("PC", List.of(field(null, "OS", "SELECT", List.of("Windows", "Mac")), version)),
                admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(read(created, "$.fields[1].shownWhen.option")).isEqualTo("Mac");
        assertThat(created)
                .bodyJson()
                .extractingPath("$.fields[1].shownWhen.field")
                .isEqualTo(0);
        assertThat(created).bodyJson().extractingPath("$.fields[0].shownWhen").isNull();
        String typeId = read(created, "$.id");
        String osId = read(created, "$.fields[0].id");
        String versionId = read(created, "$.fields[1].id");
        RequestPostProcessor customer = signedIn("supportdesk.customer@example.com", "お客様", "CUSTOMER");

        MvcTestResult windows = post(
                "/api/support-desks/" + key + "/requests",
                Map.of(
                        "requestTypeId",
                        typeId,
                        "summary",
                        "遅い",
                        "details",
                        "",
                        "answers",
                        Map.of(osId, "Windows", versionId, "15")),
                customer);
        assertThat(windows).hasStatus(HttpStatus.CREATED);
        assertThat(readAll(windows, "$.answers[*].label")).containsExactly("OS");
        assertThat(post(
                        "/api/support-desks/" + key + "/requests",
                        Map.of("requestTypeId", typeId, "summary", "遅い", "details", "", "answers", Map.of(osId, "Mac")),
                        customer))
                .hasStatus(HttpStatus.BAD_REQUEST);

        Map<String, Object> reordered = field(versionId, "macOS のバージョン", "SHORT_TEXT", List.of());
        reordered.put("shownWhen", Map.of("field", 1, "option", "Mac"));
        assertThat(put(
                        "/api/support-desks/" + key + "/request-types/" + typeId,
                        requestType("PC", List.of(reordered, field(osId, "OS", "SELECT", List.of("Windows", "Mac")))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        Map<String, Object> plain = field(versionId, "macOS のバージョン", "SHORT_TEXT", List.of());
        MvcTestResult cleared = put(
                "/api/support-desks/" + key + "/request-types/" + typeId,
                requestType("PC", List.of(field(osId, "OS", "SELECT", List.of("Windows", "Mac")), plain)),
                admin);
        assertThat(cleared).bodyJson().extractingPath("$.fields[1].shownWhen").isNull();
    }

    private String createSupportDesk() {
        String key = newKey();
        assertThat(post("/api/support-desks", supportDesk(key, "テスト"), admin)).hasStatus(HttpStatus.CREATED);
        return key;
    }

    private static String newKey() {
        return "T" + KEYS.incrementAndGet() + "X";
    }

    private static Map<String, Object> supportDesk(String key, String name) {
        return Map.of("key", key, "name", name, "description", "");
    }

    private static Map<String, Object> requestType(String name, List<Map<String, Object>> fields) {
        return Map.of("name", name, "description", "", "workCategory", "SERVICE_REQUEST", "fields", fields);
    }

    private static Map<String, Object> grouped(String name, String group) {
        return Map.of(
                "name",
                name,
                "description",
                "",
                "group",
                group,
                "workCategory",
                "SERVICE_REQUEST",
                "fields",
                List.of());
    }

    private static Map<String, Object> field(@Nullable String id, String label, String kind, List<String> options) {
        Map<String, Object> field =
                new HashMap<>(Map.of("label", label, "kind", kind, "required", true, "options", options));
        if (id != null) {
            field.put("id", id);
        }
        return field;
    }
}
