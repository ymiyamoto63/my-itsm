package com.example.backend.servicedesk.requestimport;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.UserId;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class PastRequestImportApiTest extends ApiTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    private static final DateTimeFormatter SLASHED = DateTimeFormatter.ofPattern("yyyy/M/d H:mm");

    private static final Set<String> ALLOWED_ON_IMPORTED = Set.of(
            "POST /api/requests/{key}/articles",
            "POST /api/requests/{key}/links",
            "DELETE /api/requests/{key}/links/{id}",
            "PUT /api/requests/{key}/comments/{id}",
            "DELETE /api/requests/{key}/comments/{id}");

    private static final Set<String> ABSENT_ON_IMPORTED = Set.of(
            "DELETE /api/requests/{key}/participants/emails/{email}",
            "DELETE /api/requests/{key}/major-incident",
            "PUT /api/requests/{key}/major-incident/review",
            "DELETE /api/requests/{key}/participants/{userId}",
            "POST /api/requests/{key}/comments/{id}/approval");

    private static final Set<String> FOR_CUSTOMERS = Set.of(
            "POST /api/requests/{key}/reopen",
            "POST /api/requests/{key}/replies",
            "POST /api/requests/{key}/resolve",
            "PUT /api/requests/{key}/satisfaction",
            "PUT /api/requests/{key}/sharing");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlers;

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor customer;
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("past-import.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("past-import.agent@example.com", "担当者", "AGENT");
        customer = signedIn("past-import.customer@example.com", "お客様", "CUSTOMER");
        itServiceKey = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "移行", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        openToEveryone(itServiceKey);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-78", value = "過去の問い合わせの取り込みは、すべての行を確かめて取り込めない行と理由を返し、1 行でも問題があれば何も登録しない")
    void aCheckReportsEveryRowThatCannotBeImportedAndSavesNothing() {
        String past = daysAgo(3);
        expectImported(List.of(row("OLD-1", "前に取り込んだ件", past, "")));
        List<Map<String, Object>> rows = List.of(
                row("", "番号なし", past, ""),
                row("あ".repeat(101), "長い番号", past, ""),
                row("OLD-1", "取り込み済み", past, ""),
                row("OLD-2", "1 件目", past, ""),
                row("OLD-2", "番号の重なり", past, ""),
                row("OLD-3", "", past, ""),
                row("OLD-4", "あ".repeat(256), past, ""),
                row("OLD-5", "作成日時なし", "", ""),
                row("OLD-6", "読めない日時", "2024/13/01", ""),
                row("OLD-7", "未来", daysAgo(-2), ""),
                row("OLD-8", "読めない完了", past, "昨日"),
                row("OLD-9", "未来の完了", past, daysAgo(-2)),
                row("OLD-10", "作成より前の完了", past, daysAgo(4)),
                with(row("OLD-11", "長い報告者", past, ""), "originalReporter", "あ".repeat(256)),
                with(row("OLD-12", "長い記録", past, ""), "log", "あ".repeat(10_001)),
                with(row("OLD-13", "長い詳細", past, ""), "details", "あ".repeat(10_001)),
                with(row("OLD-14", "長い顧客", past, ""), "originalCustomer", "あ".repeat(256)),
                with(row("OLD-15", "長い担当者", past, ""), "originalAssignee", "あ".repeat(256)));

        MvcTestResult checked = post(checkUri(), body(rows), admin);

        assertThat(checked).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"rows": 18, "imported": false,
                 "problems": [
                   {"row": 1, "problem": "ORIGINAL_KEY_MISSING"},
                   {"row": 2, "problem": "ORIGINAL_KEY_TOO_LONG"},
                   {"row": 3, "problem": "ORIGINAL_KEY_IMPORTED"},
                   {"row": 5, "problem": "ORIGINAL_KEY_REPEATED"},
                   {"row": 6, "problem": "SUMMARY_MISSING"},
                   {"row": 7, "problem": "SUMMARY_TOO_LONG"},
                   {"row": 8, "problem": "CREATED_AT_MISSING"},
                   {"row": 9, "problem": "CREATED_AT_INVALID"},
                   {"row": 10, "problem": "CREATED_AT_IN_FUTURE"},
                   {"row": 11, "problem": "CLOSED_AT_INVALID"},
                   {"row": 12, "problem": "CLOSED_AT_IN_FUTURE"},
                   {"row": 13, "problem": "CLOSED_BEFORE_CREATED"},
                   {"row": 14, "problem": "ORIGINAL_REPORTER_TOO_LONG"},
                   {"row": 15, "problem": "LOG_TOO_LONG"},
                   {"row": 16, "problem": "DETAILS_TOO_LONG"},
                   {"row": 17, "problem": "ORIGINAL_CUSTOMER_TOO_LONG"},
                   {"row": 18, "problem": "ORIGINAL_ASSIGNEE_TOO_LONG"}]}
                """);
        assertThat(post(importUri(), body(rows), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.imported")
                .isEqualTo(false);
        assertThat(countImported()).isEqualTo(1);
    }

    @Test
    @Requirement(id = "R69-0-79", value = "取り込んだ問い合わせは作成日時の順に番号が付いた完了の記録になり、元の番号・報告者・顧客・担当者と社内メモの記録を持ち、お客様には見えない")
    void importedRequestsAreClosedRecordsNumberedInTheOrderTheyWereCreated() {
        Map<String, Object> newer = with(
                with(
                        with(
                                with(row("OLD-20", "新しい方", daysAgo(1), daysAgo(0)), "originalReporter", "山田"),
                                "originalCustomer",
                                "旧顧客"),
                        "originalAssignee",
                        "佐藤"),
                "log",
                "電話で回答した");
        Map<String, Object> older = with(row("OLD-10", "古い方", "2024-04-01", ""), "requestTypeId", typeId);

        expectImported(List.of(newer, older));

        MvcTestResult oldest = get("/api/requests/" + itServiceKey + "-1", agent);
        assertThat(oldest).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"summary": "古い方", "requestTypeName": "相談", "workCategory": "INCIDENT",
                 "status": {"category": "CLOSED"}, "nextStatuses": [], "priority": "HIGH",
                 "reporter": {"displayName": "旧システムから移行"}, "assignee": null,
                 "origin": {"key": "OLD-10", "reporter": null}}
                """);
        assertThat(read(oldest, "$.createdAt")).isEqualTo("2024-03-31T15:00:00Z");
        assertThat(jdbc.sql("SELECT CAST(request_type_id AS text) FROM service_requests WHERE original_key = 'OLD-10'")
                        .query(String.class)
                        .single())
                .isEqualTo(typeId);
        assertThat(readAll(get("/api/requests/" + itServiceKey + "-1/activity", agent), "$[*].change.type"))
                .containsExactly("STATUS_CHANGED");
        MvcTestResult newest = get("/api/requests/" + itServiceKey + "-2", agent);
        assertThat(newest).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"summary": "新しい方", "requestTypeName": "", "workCategory": "SERVICE_REQUEST",
                 "origin": {"key": "OLD-20", "reporter": "山田", "customer": "旧顧客", "assignee": "佐藤"}}
                """);
        MvcTestResult activity = get("/api/requests/" + itServiceKey + "-2/activity", agent);
        assertThat(readAll(activity, "$[*].change.type")).containsExactlyInAnyOrder("COMMENTED", "STATUS_CHANGED");
        assertThat(readAll(activity, "$[*].actor.displayName")).containsOnly("旧システムから移行");
        assertThat(body(activity)).contains("\"internal\":true", "電話で回答した");
        assertThat(get("/api/requests/" + itServiceKey + "-2", customer)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get("/api/queue?text=佐藤&status=CLOSED&itService=" + itServiceKey, agent), "$[*].key"))
                .containsExactly(itServiceKey + "-2");
        assertThat(readAll(
                        get("/api/audit-log?area=SERVICES", admin),
                        "$.entries[?(@.action == 'PAST_REQUESTS_IMPORTED')].subject"))
                .contains(itServiceKey);
        assertThat(get("/api/services/" + itServiceKey + "/report?days=7", agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.byWorkCategory")
                .asArray()
                .isEmpty();
    }

    @Test
    @Requirement(
            id = "R69-0-83",
            value = "取り込みの各列は上限ちょうど (元の番号 100 文字、件名 255 文字、詳細と記録 10,000 文字、元の人と顧客 255 文字) まで取り込める")
    void valuesAtTheirLimitsAreImported() {
        Map<String, Object> full = row("あ".repeat(100), "あ".repeat(255), daysAgo(1), "");
        full.put("details", "あ".repeat(10_000));
        full.put("originalReporter", "あ".repeat(255));
        full.put("originalCustomer", "い".repeat(255));
        full.put("originalAssignee", "う".repeat(255));
        full.put("log", "え".repeat(10_000));

        expectImported(List.of(full));

        assertThat(get("/api/requests/" + itServiceKey + "-1", agent)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-80", value = "取り込んだ問い合わせには社内メモを足せるが、ステータス・担当者・優先度・ラベルの変更、返信、移動はできず、一括の変更でも飛ばす")
    void importedRequestsTakeOnlyInternalNotes() {
        expectImported(List.of(row("OLD-1", "記録", daysAgo(2), "")));
        String key = itServiceKey + "-1";

        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "メモ", "internal", true), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "返信", "internal", false), agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(transition(key, "IN_PROGRESS", agent)).hasStatus(HttpStatus.CONFLICT);
        assertThat(put(
                        "/api/requests/" + key + "/assignee",
                        Map.of("assigneeId", idOf("past-import.agent@example.com")),
                        agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(put("/api/requests/" + key + "/priority", Map.of("priority", "LOW"), agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(put("/api/requests/" + key + "/labels", Map.of("labels", List.of("移行")), agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(post(
                        "/api/requests/" + key + "/participants",
                        Map.of("email", "past-import.customer@example.com"),
                        agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(post("/api/requests/" + key + "/participants", Map.of("email", "boss@example.com"), agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(post(
                        "/api/requests/" + key + "/move",
                        Map.of("itServiceKey", itServiceKey, "requestTypeId", typeId),
                        agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(post(
                        "/api/requests/" + key + "/work-logs",
                        Map.of("minutes", 30, "workedOn", LocalDate.now(TOKYO).toString(), "note", "調査"),
                        agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(put("/api/requests/" + key + "/assets", Map.of("assetIds", List.of()), agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(put("/api/requests/" + key + "/services", Map.of("serviceIds", List.of()), agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(post(
                        "/api/requests/" + key + "/approval/approvers",
                        Map.of("email", "past-import.agent@example.com"),
                        agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(put("/api/requests/" + key + "/major-incident", Map.of(), agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(post(
                        "/api/queue/bulk",
                        Map.of("keys", List.of(key), "change", Map.of("type", "PRIORITY", "priority", "LOW")),
                        agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.skipped")
                .asArray()
                .containsExactly(key);
    }

    @Test
    @Requirement(id = "R69-0-80")
    void everyEndpointThatChangesARequestRefusesAnImportedOne() {
        String change = typeOf("変更", "CHANGE");
        String problem = typeOf("問題", "PROBLEM");
        expectImported(List.of(
                row("OLD-1", "記録", daysAgo(4), ""),
                with(row("OLD-2", "変更の記録", daysAgo(3), ""), "requestTypeId", change),
                with(row("OLD-3", "問題の記録", daysAgo(2), ""), "requestTypeId", problem)));
        String key = itServiceKey + "-1";
        String someone = idOf("past-import.agent@example.com");
        String anyId = UUID.randomUUID().toString();
        Map<String, Map<String, Object>> bodies = new HashMap<>();
        bodies.put(
                "POST /api/requests/{key}/announcements",
                Map.of(
                        "title",
                        "t",
                        "body",
                        "b",
                        "itServiceKey",
                        itServiceKey,
                        "startsAt",
                        time.instant().toString(),
                        "tone",
                        "INFO"));
        bodies.put("POST /api/requests/{key}/approval", Map.of("decision", "APPROVED"));
        bodies.put("POST /api/requests/{key}/approval/approvers", Map.of("email", "past-import.agent@example.com"));
        bodies.put("DELETE /api/requests/{key}/approval/approvers/{userId}", Map.of());
        bodies.put("PUT /api/requests/{key}/assets", Map.of("assetIds", List.of()));
        bodies.put("PUT /api/requests/{key}/assignee", Map.of("assigneeId", someone));
        bodies.put("PUT /api/requests/{key}/change-record", Map.of("type", "NORMAL", "rollbackPlan", "戻す"));
        bodies.put("PUT /api/requests/{key}/change-record/review", Map.of("result", "SUCCESS", "notes", ""));
        bodies.put("POST /api/requests/{key}/comments", Map.of("body", "返信", "internal", false));
        bodies.put("POST /api/requests/{key}/comments/{id}/approval", Map.of("decision", "APPROVED"));
        bodies.put("PUT /api/requests/{key}/labels", Map.of("labels", List.of("移行")));
        bodies.put("DELETE /api/requests/{key}/participants/emails/{email}", Map.of());
        bodies.put("PUT /api/requests/{key}/major-incident", Map.of());
        bodies.put("DELETE /api/requests/{key}/major-incident", Map.of());
        bodies.put("PUT /api/requests/{key}/major-incident/review", Map.of("cause", "c", "actions", "a"));
        bodies.put("POST /api/requests/{key}/move", Map.of("itServiceKey", itServiceKey, "requestTypeId", typeId));
        bodies.put("POST /api/requests/{key}/participants", Map.of("email", "past-import.customer@example.com"));
        bodies.put("DELETE /api/requests/{key}/participants/{userId}", Map.of());
        bodies.put("PUT /api/requests/{key}/priority", Map.of("priority", "LOW"));
        bodies.put(
                "PUT /api/requests/{key}/problem-record",
                Map.of("rootCause", "r", "workaround", "", "knownError", false));
        bodies.put("POST /api/requests/{key}/replies", Map.of("body", "返信"));
        bodies.put("PUT /api/requests/{key}/services", Map.of("serviceIds", List.of()));
        bodies.put("PUT /api/requests/{key}/staff-fields/{id}", Map.of("value", "v"));
        bodies.put("POST /api/requests/{key}/tasks", Map.of("title", "t"));
        bodies.put("PUT /api/requests/{key}/tasks/{id}", Map.of("title", "t", "status", "DONE"));
        bodies.put("DELETE /api/requests/{key}/tasks/{id}", Map.of());
        bodies.put("PUT /api/requests/{key}/team", Map.of());
        bodies.put("POST /api/requests/{key}/transitions", Map.of("statusId", anyId));
        bodies.put("PUT /api/requests/{key}/vendor", Map.of("vendorId", anyId, "reference", ""));
        bodies.put("DELETE /api/requests/{key}/vendor", Map.of());
        bodies.put(
                "POST /api/requests/{key}/work-logs",
                Map.of("minutes", 30, "workedOn", LocalDate.now(TOKYO).toString(), "note", "調査"));
        bodies.put("POST /api/requests/{key}/reopen", Map.of());
        bodies.put("POST /api/requests/{key}/resolve", Map.of());
        bodies.put("PUT /api/requests/{key}/satisfaction", Map.of("rating", 5, "comment", ""));
        bodies.put("PUT /api/requests/{key}/sharing", Map.of());
        List<String> unexpected = new ArrayList<>();
        for (String endpoint : endpointsThatChangeARequest()) {
            if (ALLOWED_ON_IMPORTED.contains(endpoint)) {
                continue;
            }
            boolean forCustomers = FOR_CUSTOMERS.contains(endpoint);
            HttpStatus expected =
                    forCustomers || ABSENT_ON_IMPORTED.contains(endpoint) ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT;
            Map<String, Object> body = bodies.get(endpoint);
            if (body == null) {
                unexpected.add(endpoint + " is not classified for imported requests");
                continue;
            }
            String[] parts = endpoint.split(" ", 2);
            String uri = parts[1].replace("{key}", keyFor(endpoint))
                    .replace("{key}", key)
                    .replace("{email}", "boss@example.com")
                    .replaceAll("\\{[^}]+}", anyId);
            RequestPostProcessor as = forCustomers ? customer : admin;
            MvcTestResult result = switch (parts[0]) {
                case "POST" -> post(uri, body, as);
                case "PUT" -> put(uri, body, as);
                default -> delete(uri, as);
            };
            if (result.getResponse().getStatus() != expected.value()) {
                unexpected.add(endpoint + " -> " + result.getResponse().getStatus() + ", expected " + expected.value());
            }
        }
        assertThat(unexpected).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-80")
    void theRecordsOfAnImportedChangeOrProblemStayAsTheyWere() {
        String change = typeOf("変更", "CHANGE");
        String problem = typeOf("問題", "PROBLEM");
        expectImported(List.of(
                with(row("OLD-1", "変更の記録", daysAgo(3), ""), "requestTypeId", change),
                with(row("OLD-2", "問題の記録", daysAgo(2), ""), "requestTypeId", problem)));

        assertThat(put(
                        "/api/requests/" + itServiceKey + "-1/change-record",
                        Map.of("type", "NORMAL", "rollbackPlan", "戻す"),
                        agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(put(
                        "/api/requests/" + itServiceKey + "-1/change-record/review",
                        Map.of("result", "SUCCESS", "notes", ""),
                        agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(put(
                        "/api/requests/" + itServiceKey + "-2/problem-record",
                        Map.of("rootCause", "原因", "workaround", "", "knownError", false),
                        agent))
                .hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    @Requirement(id = "R69-0-81", value = "過去の問い合わせを取り込めるのは管理者だけで、完了のステータスが無いサービスには取り込めない")
    void onlyAdminsImportAndAServiceWithoutAClosedStatusTakesNone() {
        List<Map<String, Object>> rows = List.of(row("OLD-1", "記録", daysAgo(2), ""));

        assertThat(post(checkUri(), body(rows), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(importUri(), body(rows), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(checkUri(), Map.of("zone", "Mars/Base", "rows", rows), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        checkUri(),
                        body(List.of(with(
                                row("OLD-1", "記録", daysAgo(2), ""),
                                "requestTypeId",
                                "00000000-0000-0000-0000-000000000000"))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        jdbc.sql("""
                        UPDATE workflow_statuses SET category = 'RESOLVED'
                        WHERE service_id = (SELECT id FROM services WHERE key = :key) AND category = 'CLOSED'
                        """).param("key", itServiceKey).update();
        assertThat(post(checkUri(), body(rows), admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(countImported()).isZero();
    }

    @Test
    @Requirement(id = "R69-0-394", value = "過去の依頼の取り込みは 1 回 10,000 行まで")
    void anImportTakesAtMostTenThousandRows() {
        String past = daysAgo(2);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int index = 1; index <= 10_000; index++) {
            rows.add(row("MANY-" + index, "記録 " + index, past, ""));
        }

        assertThat(post(checkUri(), body(rows), admin))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("{\"rows\": 10000, \"imported\": false, \"problems\": []}");
        rows.add(row("MANY-10001", "記録 10001", past, ""));
        assertThat(post(checkUri(), body(rows), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(importUri(), body(rows), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(countImported()).isZero();
    }

    @Test
    @Requirement(id = "R69-0-84", value = "取り込んだ問い合わせの報告者「旧システムから移行」のアカウントは、管理者もユーザーとして変えたり招待したりできない")
    void theMigrationAccountIsNotAUserAdminsManage() {
        String migration = UserId.MIGRATION_ACCOUNT.value().toString();

        assertThat(put(
                        "/api/users/" + migration,
                        Map.of("displayName", "旧システムから移行", "role", "CUSTOMER", "active", true),
                        admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/users/" + migration + "/invitation", Map.of(), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    private String keyFor(String endpoint) {
        if (endpoint.contains("/change-record")) {
            return itServiceKey + "-2";
        }
        return endpoint.contains("/problem-record") ? itServiceKey + "-3" : "{key}";
    }

    private List<String> endpointsThatChangeARequest() {
        return handlers.getHandlerMethods().keySet().stream()
                .flatMap(info -> info.getMethodsCondition().getMethods().stream()
                        .filter(method -> method != RequestMethod.GET)
                        .flatMap(method -> info.getPatternValues().stream()
                                .filter(pattern -> pattern.startsWith("/api/requests/{key}/"))
                                .map(pattern -> method + " " + pattern)))
                .sorted()
                .toList();
    }

    private void expectImported(List<Map<String, Object>> rows) {
        assertThat(post(importUri(), body(rows), admin))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("{\"imported\": true, \"problems\": []}");
    }

    private int countImported() {
        return jdbc.sql("""
                        SELECT count(*) FROM service_requests r JOIN services s ON s.id = r.service_id
                        WHERE s.key = :key AND r.original_key IS NOT NULL
                        """).param("key", itServiceKey).query(Integer.class).single();
    }

    private String typeOf(String name, String workCategory) {
        return read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", workCategory, "fields", List.of()),
                        admin),
                "$.id");
    }

    private String checkUri() {
        return importUri() + "/check";
    }

    private String importUri() {
        return "/api/services/" + itServiceKey + "/past-requests/import";
    }

    private static Map<String, Object> body(List<Map<String, Object>> rows) {
        return Map.of("zone", TOKYO.getId(), "rows", rows);
    }

    private String daysAgo(int days) {
        return SLASHED.format(time.instant().minus(Duration.ofDays(days)).atZone(TOKYO));
    }

    private static Map<String, Object> row(String key, String summary, String createdAt, String closedAt) {
        Map<String, Object> row = new HashMap<>();
        row.put("originalKey", key);
        row.put("summary", summary);
        row.put("details", "");
        row.put("requestTypeId", null);
        row.put("priority", summary.equals("古い方") ? "HIGH" : "MEDIUM");
        row.put("createdAt", createdAt);
        row.put("closedAt", closedAt);
        row.put("originalReporter", "");
        row.put("originalCustomer", "");
        row.put("originalAssignee", "");
        row.put("log", "");
        return row;
    }

    private static Map<String, Object> with(Map<String, Object> row, String field, Object value) {
        Map<String, Object> changed = new HashMap<>(row);
        changed.put(field, value);
        return changed;
    }
}
