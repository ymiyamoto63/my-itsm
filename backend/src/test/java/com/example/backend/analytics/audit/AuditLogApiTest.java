package com.example.backend.analytics.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.integration.notification.domain.CustomerEvent;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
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
    @Requirement(id = "R69-0-279", value = "設定の変更は、誰がいつ何をどう変えたかとともに監査ログに残り、何も変わらない保存は残らない")
    void userAdministrationIsRecordedWithWhatChanged() {
        String email = "audited" + run + "@example.com";
        MvcTestResult invited =
                post("/api/users", Map.of("email", email, "displayName", "監査 一郎", "role", "CUSTOMER"), admin);
        String userId = read(invited, "$.user.id");
        Map<String, Object> update = Map.of("displayName", "監査 次郎", "role", "AGENT", "active", false);
        put("/api/users/" + userId, update, admin);
        put("/api/users/" + userId, update, admin);
        put("/api/settings/assistant", Map.of("enabled", false), admin);
        put("/api/settings/assistant", Map.of("enabled", false), admin);
        put("/api/settings/assistant", Map.of("enabled", true), admin);

        assertThat(entries("USERS"))
                .containsExactly(
                        Map.of(
                                "action", "ASSISTANT_CHANGED",
                                "subject", "",
                                "changes", List.of(change("assistantEnabled", "false", "true"))),
                        Map.of(
                                "action", "ASSISTANT_CHANGED",
                                "subject", "",
                                "changes", List.of(change("assistantEnabled", "true", "false"))),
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
        assertThat(entries("SERVICES")).isEmpty();
    }

    @Test
    @Requirement(id = "R67-2-1", value = "API トークンの発行と取り消し、アプリへの許可、パスワードの変更は、本人の操作として監査ログに残る")
    void apiTokensAreRecordedAsTheOwnersOwnAction() {
        post("/api/account/tokens", Map.of("name", "監視ツール"), admin);
        String id = read(post("/api/account/tokens", Map.of("name", "バックアップ"), admin), "$.token.id");
        post("/api/account/tokens", Map.of("name", "日報"), admin);
        delete("/api/account/tokens/" + id, admin);

        String owner = "監査 管理者 <audit.admin" + run + "@example.com>";
        assertThat(entries("USERS"))
                .containsExactly(
                        Map.of(
                                "action",
                                "API_TOKEN_REVOKED",
                                "subject",
                                owner,
                                "changes",
                                List.of(change("name", "バックアップ", ""))),
                        Map.of(
                                "action",
                                "API_TOKEN_ISSUED",
                                "subject",
                                owner,
                                "changes",
                                List.of(change("name", "", "日報"))),
                        Map.of(
                                "action",
                                "API_TOKEN_ISSUED",
                                "subject",
                                owner,
                                "changes",
                                List.of(change("name", "", "バックアップ"))),
                        Map.of(
                                "action",
                                "API_TOKEN_ISSUED",
                                "subject",
                                owner,
                                "changes",
                                List.of(change("name", "", "監視ツール"))));
    }

    @Test
    @Requirement(id = "R69-0-279")
    void itServiceSettingsAreRecordedWithWhatChanged() {
        String key = "AU" + RUNS.incrementAndGet() + "X";
        String itService = "/api/services/" + key;
        post("/api/services", Map.of("key", key, "name", "監査", "description", ""), admin);
        Map<String, Object> details = Map.of("name", "監査のサービス", "description", "", "repliesNeedApproval", true);
        put(itService, details, admin);
        put(itService, details, admin);
        Map<String, Object> portal = Map.of("greeting", "ようこそ", "color", "GREEN", "icon", "CLOUD");
        put(itService + "/portal", portal, admin);
        put(itService + "/portal", portal, admin);
        String typeId = read(post(itService + "/request-types", requestType("質問", List.of("内容")), admin), "$.id");
        String fieldId = read(get(itService + "/request-types/" + typeId, admin), "$.fields[0].id");
        Map<String, Object> changedType = typeWith("お問い合わせ", List.of(fieldWithId(fieldId, "内容"), field("連絡先")));
        String addedId = read(put(itService + "/request-types/" + typeId, changedType, admin), "$.fields[1].id");
        put(
                itService + "/request-types/" + typeId,
                typeWith("お問い合わせ", List.of(fieldWithId(fieldId, "内容"), fieldWithId(addedId, "連絡先"))),
                admin);
        String otherId = read(post(itService + "/request-types", requestType("その他", List.of()), admin), "$.id");
        String address = "audit" + run + "@mail.test";
        put(itService + "/email-channel", Map.of("address", address, "requestTypeId", typeId), admin);
        put(itService + "/email-channel", Map.of("address", address, "requestTypeId", typeId), admin);
        put(itService + "/email-channel", Map.of("address", address, "requestTypeId", otherId), admin);
        delete(itService + "/email-channel", admin);
        delete(itService + "/email-channel", admin);
        delete(itService + "/request-types/" + otherId, admin);

        assertThat(entries("SERVICES"))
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
                                "PORTAL_CHANGED",
                                "subject",
                                key,
                                "changes",
                                List.of(
                                        change("greeting", "", "ようこそ"),
                                        change("color", "BLUE", "GREEN"),
                                        change("icon", "HEADSET", "CLOUD"))),
                        Map.of(
                                "action",
                                "SERVICE_DETAILS_CHANGED",
                                "subject",
                                key,
                                "changes",
                                List.of(
                                        change("name", "監査", "監査のサービス"),
                                        change("repliesNeedApproval", "false", "true"))),
                        Map.of(
                                "action",
                                "SERVICE_CREATED",
                                "subject",
                                key,
                                "changes",
                                List.of(change("name", "", "監査"))));
        assertThat(entries("USERS")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-279")
    void departmentCalendarsAreRecordedWithWhatChanged() {
        String name = "営業時間の部 " + RUNS.incrementAndGet();
        String id = read(post("/api/departments", Map.of("name", name, "members", List.of()), admin), "$.id");
        Map<String, Object> calendar = Map.of(
                "timeZone", "Europe/London",
                "workingHours", List.of(Map.of("day", "MONDAY", "start", "09:00", "end", "17:00")),
                "holidays", List.of(Map.of("date", "2026-12-25", "name", "クリスマス")));
        put("/api/departments/" + id + "/calendar", calendar, admin);
        put("/api/departments/" + id + "/calendar", calendar, admin);

        assertThat(entries("USERS").subList(0, 2))
                .containsExactly(
                        Map.of(
                                "action",
                                "CALENDAR_CHANGED",
                                "subject",
                                name,
                                "changes",
                                List.of(change("zone", "Asia/Tokyo", "Europe/London"), change("holidays", "0", "1"))),
                        Map.of(
                                "action",
                                "DEPARTMENT_CREATED",
                                "subject",
                                name,
                                "changes",
                                List.of(change("name", "", name))));
    }

    @Test
    @Requirement(id = "R69-0-280", value = "監査ログは、ユーザー・資産・ヘルプセンター・サービスの区分で絞り込め (選ばなければすべて)、新しい順に 50 件ずつ出し、続きは古いほうへたどれる")
    void theWholeLogListsEveryArea() {
        put("/api/settings/assistant", Map.of("enabled", false), admin);
        put("/api/settings/assistant", Map.of("enabled", true), admin);
        String key = "AW" + RUNS.incrementAndGet() + "X";
        post("/api/services", Map.of("key", key, "name", "全体", "description", ""), admin);

        MvcTestResult all = get("/api/audit-log", admin);

        assertThat(all).hasStatusOk();
        assertThat(JsonPath.<List<String>>read(body(all), "$.entries[0:3].action"))
                .containsExactly("SERVICE_CREATED", "ASSISTANT_CHANGED", "ASSISTANT_CHANGED");
        assertThat(JsonPath.<String>read(body(all), "$.entries[0].actor.displayName"))
                .isEqualTo("監査 管理者");
    }

    @Test
    @Requirement(id = "R69-0-280")
    void olderEntriesComeInPages() {
        for (int i = 0; i < 26; i++) {
            put("/api/settings/assistant", Map.of("enabled", false), admin);
            put("/api/settings/assistant", Map.of("enabled", true), admin);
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
    @Requirement(id = "R69-0-279")
    void organizationsAreRecordedWithTheirMembers() {
        String name = "監査の会社 " + run;
        String customerEmail = "audit.member" + run + "@example.com";
        signedIn(customerEmail, "監査 会員", "CUSTOMER");
        String colleagueEmail = "audit.colleague" + run + "@example.com";
        signedIn(colleagueEmail, "監査 同僚", "CUSTOMER");
        String organization = read(post("/api/organizations", Map.of("name", name), admin), "$.id");
        String uri = "/api/organizations/" + organization;
        put(uri, Map.of("name", name + " 本社"), admin);
        put(uri, Map.of("name", name + " 本社"), admin);
        post(uri + "/members", Map.of("email", colleagueEmail), admin);
        post(uri + "/members", Map.of("email", customerEmail), admin);
        post(uri + "/members", Map.of("email", customerEmail), admin);
        delete(uri + "/members/" + idOf(customerEmail), admin);
        delete(uri + "/members/" + idOf(customerEmail), admin);
        delete(uri, admin);

        String member = "監査 会員 <" + customerEmail + ">";
        assertThat(entries("USERS"))
                .containsExactly(
                        Map.of("action", "ORGANIZATION_DELETED", "subject", name + " 本社", "changes", List.of()),
                        Map.of(
                                "action",
                                "ORGANIZATION_MEMBER_REMOVED",
                                "subject",
                                name + " 本社",
                                "changes",
                                List.of(change("member", member, ""))),
                        Map.of(
                                "action",
                                "ORGANIZATION_MEMBER_ADDED",
                                "subject",
                                name + " 本社",
                                "changes",
                                List.of(change("member", "", member))),
                        Map.of(
                                "action",
                                "ORGANIZATION_MEMBER_ADDED",
                                "subject",
                                name + " 本社",
                                "changes",
                                List.of(change("member", "", "監査 同僚 <" + colleagueEmail + ">"))),
                        Map.of(
                                "action",
                                "ORGANIZATION_RENAMED",
                                "subject",
                                name + " 本社",
                                "changes",
                                List.of(change("name", name, name + " 本社"))),
                        Map.of("action", "ORGANIZATION_CREATED", "subject", name, "changes", List.of()),
                        Map.of("action", "CUSTOMER_COMPANY_CREATED", "subject", name, "changes", List.of()));
    }

    @Test
    @Requirement(id = "R69-0-279")
    void customerCompaniesAreRecordedWithTheMovesOfTheirOrganizations() {
        String name = "監査の企業 " + run;
        String company = read(post("/api/customer-companies", Map.of("name", name), admin), "$.id");
        String other = read(post("/api/customer-companies", Map.of("name", name + " 別"), admin), "$.id");
        String organization =
                read(post("/api/organizations", Map.of("name", name + " 支店", "companyId", company), admin), "$.id");
        put("/api/customer-companies/" + company, Map.of("name", name + " 本社"), admin);
        put("/api/customer-companies/" + company, Map.of("name", name + " 本社"), admin);
        put("/api/organizations/" + organization + "/company", Map.of("companyId", other), admin);
        put("/api/organizations/" + organization + "/company", Map.of("companyId", other), admin);
        delete("/api/customer-companies/" + company, admin);

        assertThat(entries("USERS"))
                .containsExactly(
                        Map.of("action", "CUSTOMER_COMPANY_DELETED", "subject", name + " 本社", "changes", List.of()),
                        Map.of(
                                "action",
                                "ORGANIZATION_MOVED",
                                "subject",
                                name + " 支店",
                                "changes",
                                List.of(change("company", name + " 本社", name + " 別"))),
                        Map.of(
                                "action",
                                "CUSTOMER_COMPANY_RENAMED",
                                "subject",
                                name + " 本社",
                                "changes",
                                List.of(change("name", name, name + " 本社"))),
                        Map.of("action", "ORGANIZATION_CREATED", "subject", name + " 支店", "changes", List.of()),
                        Map.of("action", "CUSTOMER_COMPANY_CREATED", "subject", name + " 別", "changes", List.of()),
                        Map.of("action", "CUSTOMER_COMPANY_CREATED", "subject", name, "changes", List.of()));
    }

    @Test
    @Requirement(id = "R69-0-279")
    void howRequestsAreHandledIsRecorded() {
        String key = "AP" + RUNS.incrementAndGet() + "X";
        String itService = "/api/services/" + key;
        post("/api/services", Map.of("key", key, "name", "進め方", "description", ""), admin);
        MvcTestResult workflow = get(itService + "/workflow", admin);
        List<Map<String, Object>> statuses = JsonPath.read(body(workflow), "$.statuses[*]['id','name','category']");
        List<Map<String, Object>> renamed = new ArrayList<>(statuses);
        Map<String, Object> first = new HashMap<>(statuses.getFirst());
        first.put("name", "受付");
        renamed.set(0, first);
        Map<String, Object> changedWorkflow = Map.of(
                "statuses", renamed, "initial", 0, "transitions", JsonPath.read(body(workflow), "$.transitions"));
        put(itService + "/workflow", changedWorkflow, admin);
        put(itService + "/workflow", changedWorkflow, admin);
        List<Map<String, Object>> metrics = JsonPath.read(body(get(itService + "/sla-metrics", admin)), "$.metrics[*]");
        Map<String, Object> firstResponse = new HashMap<>(metrics.getFirst());
        firstResponse.put(
                "goals",
                List.of(
                        Map.of("priority", "HIGH", "targetMinutes", 999),
                        Map.of("priority", "MEDIUM", "targetMinutes", 240),
                        Map.of("priority", "LOW", "targetMinutes", 480),
                        Map.of("priority", "LOWEST", "targetMinutes", 960)));
        List<Map<String, Object>> changedMetrics = List.of(firstResponse, metrics.get(1));
        put(itService + "/sla-metrics", Map.of("metrics", changedMetrics), admin);
        put(itService + "/sla-metrics", Map.of("metrics", changedMetrics), admin);
        String notice = itService + "/customer-notices/SUBMITTED";
        put(notice, Map.of("enabled", false, "subject", "受け付けました", "body", "本文"), admin);
        put(notice, Map.of("enabled", false, "subject", "受け付けました", "body", "本文"), admin);
        delete(notice, admin);
        delete(notice, admin);
        String rules = itService + "/automation/rules";
        Map<String, Object> conditions = Map.of(
                "requestTypes",
                List.of(),
                "priorities",
                List.of(),
                "statuses",
                List.of(),
                "workCategories",
                List.of(),
                "labels",
                List.of(),
                "assignee",
                "ANY");
        Map<String, Object> comment = Map.of("type", "COMMENT", "body", "受付", "internal", false);
        Map<String, Object> rule = Map.of(
                "name",
                "受付の返信",
                "enabled",
                true,
                "trigger",
                "REQUEST_CREATED",
                "conditions",
                conditions,
                "actions",
                List.of(comment));
        String ruleId = read(post(rules, rule, admin), "$.id");
        Map<String, Object> changedRule = new HashMap<>(rule);
        changedRule.put("name", "最初の返信");
        changedRule.put("enabled", false);
        put(rules + "/" + ruleId, changedRule, admin);
        put(rules + "/" + ruleId, changedRule, admin);
        delete(rules + "/" + ruleId, admin);

        List<Map<String, Object>> recorded = entries("SERVICES");

        String resolution = "解決（開始: 依頼の作成、停止: 解決、一時停止: お客様の返信待ち、"
                + "目標: HIGHEST 240 分 / HIGH 480 分 / MEDIUM 960 分 / LOW 2400 分 / LOWEST 4800 分）";
        assertThat(recorded)
                .containsExactly(
                        Map.of("action", "AUTOMATION_RULE_DELETED", "subject", key + " / 最初の返信", "changes", List.of()),
                        Map.of(
                                "action",
                                "AUTOMATION_RULE_CHANGED",
                                "subject",
                                key + " / 最初の返信",
                                "changes",
                                List.of(change("name", "受付の返信", "最初の返信"), change("enabled", "true", "false"))),
                        Map.of("action", "AUTOMATION_RULE_CREATED", "subject", key + " / 受付の返信", "changes", List.of()),
                        Map.of(
                                "action",
                                "CUSTOMER_NOTICE_RESET",
                                "subject",
                                key,
                                "changes",
                                List.of(
                                        change("notice", "", "SUBMITTED"),
                                        change("enabled", "false", "true"),
                                        change("subject", "受け付けました", "依頼を受け付けました: {{summary}}"),
                                        Map.of("field", "body", "before", "本文", "after", standardBody()))),
                        Map.of(
                                "action",
                                "CUSTOMER_NOTICE_CHANGED",
                                "subject",
                                key,
                                "changes",
                                List.of(
                                        change("notice", "", "SUBMITTED"),
                                        change("enabled", "true", "false"),
                                        change("subject", "依頼を受け付けました: {{summary}}", "受け付けました"),
                                        Map.of("field", "body", "before", standardBody(), "after", "本文"))),
                        Map.of(
                                "action",
                                "SLA_METRICS_CHANGED",
                                "subject",
                                key,
                                "changes",
                                List.of(change(
                                        "slaMetrics",
                                        "初回応答（開始: 依頼の作成、停止: 最初の返信、一時停止: なし、"
                                                + "目標: HIGHEST 30 分 / HIGH 60 分 / MEDIUM 240 分 / LOW 480 分 / LOWEST 960 分）、"
                                                + resolution,
                                        "初回応答（開始: 依頼の作成、停止: 最初の返信、一時停止: なし、"
                                                + "目標: HIGH 999 分 / MEDIUM 240 分 / LOW 480 分 / LOWEST 960 分）、"
                                                + resolution))),
                        Map.of(
                                "action",
                                "WORKFLOW_CHANGED",
                                "subject",
                                key,
                                "changes",
                                List.of(change(
                                        "statuses",
                                        names(statuses),
                                        "受付"
                                                + names(statuses)
                                                        .substring(
                                                                names(statuses).indexOf(","))))),
                        Map.of(
                                "action",
                                "SERVICE_CREATED",
                                "subject",
                                key,
                                "changes",
                                List.of(change("name", "", "進め方"))));
    }

    @Test
    @Requirement(id = "R69-0-280")
    void assetTypesAreRecordedInTheirOwnArea() {
        String name = "監査の機器 " + run;
        String type = read(post("/api/asset-types", Map.of("name", name, "attributes", List.of("型番")), admin), "$.id");
        Map<String, Object> changed = Map.of("name", name, "attributes", List.of("型番", "設置場所"));
        put("/api/asset-types/" + type, changed, admin);
        put("/api/asset-types/" + type, changed, admin);
        delete("/api/asset-types/" + type, admin);

        assertThat(entries("ASSETS"))
                .containsExactly(
                        Map.of("action", "ASSET_TYPE_DELETED", "subject", name, "changes", List.of()),
                        Map.of(
                                "action",
                                "ASSET_TYPE_CHANGED",
                                "subject",
                                name,
                                "changes",
                                List.of(change("attributes", "型番", "型番, 設置場所"))),
                        Map.of("action", "ASSET_TYPE_CREATED", "subject", name, "changes", List.of()));
        assertThat(entries("SERVICES")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-281", value = "監査ログを読めるのは管理者だけ")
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

    private static String names(List<Map<String, Object>> statuses) {
        return statuses.stream().map(status -> (String) status.get("name")).collect(Collectors.joining(", "));
    }

    private static String standardBody() {
        return CustomerEvent.SUBMITTED.standard().body();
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
}
