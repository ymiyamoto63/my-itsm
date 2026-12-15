package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.servicedesk.request.application.RequestDesk;
import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class QueueFilterApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor otherAgent;
    private RequestPostProcessor customer;
    private String agentId = "";
    private String itService = "";
    private String otherItService = "";
    private String typeA = "";
    private String typeB = "";
    private String typeC = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        admin = signedIn("filter.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("filter.agent@example.com", "担当者", "AGENT");
        otherAgent = signedIn("filter.other@example.com", "別の担当者", "AGENT");
        customer = signedIn("filter.customer@example.com", "アリス", "CUSTOMER");
        agentId = idOf("filter.agent@example.com");

        itService = "F" + run + "A";
        otherItService = "F" + run + "B";
        createItService(itService);
        createItService(otherItService);
        typeA = createType(itService, "種類 A");
        typeB = createType(itService, "種類 B");
        typeC = createType(otherItService, "種類 C");
    }

    @Test
    @Requirement(id = "R69-0-7", value = "スタッフはキューを、サービス・リクエストタイプ・ステータスの分類・優先度・担当者・報告者とその組織・作成や更新からの日数で絞り込み、並べ替えられる")
    void narrowsTheQueueByEveryCondition() {
        String unassigned = submit(itService, typeA);
        String assigned = submit(itService, typeB);
        String resolved = submit(otherItService, typeC);
        assertThat(put("/api/requests/" + assigned + "/assignee", assignee(agentId), admin))
                .hasStatusOk();
        assertThat(put("/api/requests/" + assigned + "/priority", Map.of("priority", "HIGH"), admin))
                .hasStatusOk();
        assertThat(transition(resolved, "RESOLVED", admin)).hasStatusOk();
        String both = "itService=" + itService + "&itService=" + otherItService;

        assertThat(queue(both, agent)).containsExactlyInAnyOrder(unassigned, assigned, resolved);
        assertThat(queue("itService=" + itService, agent)).containsExactlyInAnyOrder(unassigned, assigned);
        assertThat(queue(both + "&requestType=" + typeB + "&requestType=" + typeC, agent))
                .containsExactlyInAnyOrder(assigned, resolved);
        assertThat(queue(both + "&status=RESOLVED&status=CLOSED", agent)).containsExactly(resolved);
        assertThat(queue(both + "&priority=HIGH", agent)).containsExactly(assigned);
        assertThat(queue(both + "&priority=HIGH&priority=MEDIUM&status=WAITING_FOR_SUPPORT", agent))
                .containsExactlyInAnyOrder(unassigned, assigned);
        assertThat(queue(both + "&assignee=none", agent)).containsExactlyInAnyOrder(unassigned, resolved);
        assertThat(queue(both + "&assignee=me", agent)).containsExactly(assigned);
        assertThat(queue(both + "&assignee=me", otherAgent)).isEmpty();
        assertThat(queue(both + "&assignee=" + agentId, admin)).containsExactly(assigned);
        assertThat(queue(both + "&assignee=none&assignee=" + agentId, admin))
                .containsExactlyInAnyOrder(unassigned, assigned, resolved);
        assertThat(queue("", agent)).contains(unassigned, assigned, resolved);
    }

    @Test
    @Requirement(id = "R69-0-9", value = "キューは、終わっていない SLA の指標の残りが 1 時間以内の依頼と、SLA の目標を過ぎた依頼に絞り込める")
    void narrowsTheQueueBySla() {
        roundTheClock(itService);
        String fresh = submit(itService, typeA);
        String atRisk = submit(itService, typeA);
        String breached = submit(itService, typeA);
        age(atRisk, "3 hours 30 minutes");
        age(breached, "30 days");

        assertThat(queue("itService=" + itService, agent)).containsExactlyInAnyOrder(fresh, atRisk, breached);
        assertThat(queue("itService=" + itService + "&sla=ANY", agent))
                .containsExactlyInAnyOrder(fresh, atRisk, breached);
        assertThat(queue("itService=" + itService + "&sla=AT_RISK", agent)).containsExactly(atRisk);
        assertThat(queue("itService=" + itService + "&sla=BREACHED", agent)).containsExactly(breached);
    }

    @Test
    @Requirement(id = "R69-0-8", value = "キューの言葉の検索は、番号・件名・詳細・コメントにすべての言葉を含む依頼を探し、言葉は 200 文字・10 語まで")
    void findsRequestsByEveryWordInTheirKeySummaryDetailsOrComments() {
        String vpn = submit(itService, typeA, "VPN につながらない", "自宅から 100% 失敗する");
        String printer = submit(itService, typeA, "プリンターが紙詰まり", "3 階の_共有機");
        String commented = submit(itService, typeA, "依頼", "");
        assertThat(post(
                        "/api/requests/" + commented + "/comments",
                        Map.of("body", "ＶＰＮ の証明書を更新しました", "internal", true),
                        agent))
                .hasStatus(HttpStatus.CREATED);
        String scope = "itService=" + itService + "&text=";

        assertThat(queue(scope + "vpn", agent)).containsExactlyInAnyOrder(vpn, commented);
        assertThat(queue(scope + "vpn 自宅", agent)).containsExactly(vpn);
        assertThat(queue(scope + "  証明書  ", agent)).containsExactly(commented);
        assertThat(queue(scope + printer.toLowerCase(Locale.ROOT), agent)).containsExactly(printer);
        assertThat(queue(scope + "100%", agent)).containsExactly(vpn);
        assertThat(queue(scope + "%", agent)).containsExactly(vpn);
        assertThat(queue(scope + "_", agent)).containsExactly(printer);
        assertThat(queue(scope + "紙詰まり 自宅", agent)).isEmpty();
        assertThat(queue(scope, agent)).containsExactlyInAnyOrder(vpn, printer, commented);
        assertThat(mvc.get().uri("/api/queue?text=" + "あ".repeat(201)).with(agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/queue?text=" + "a b c d e f g h i j k").with(agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-7")
    void narrowsTheQueueByReporterOrTheirOrganization() {
        RequestPostProcessor bob = signedIn("filter.bob@example.com", "ボブ 経理", "CUSTOMER");
        String organization = read(post("/api/organizations", Map.of("name", "経理部 " + itService), admin), "$.id");
        assertThat(post(
                        "/api/organizations/" + organization + "/members",
                        Map.of("email", "filter.bob@example.com"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        String alices = submit(itService, typeA);
        String bobs = submitAs(itService, typeA, bob);
        String scope = "itService=" + itService + "&reporter=";

        assertThat(queue(scope + "ありす", agent)).isEmpty();
        assertThat(queue(scope + "アリス", agent)).containsExactly(alices);
        assertThat(queue(scope + "FILTER.BOB@", agent)).containsExactly(bobs);
        assertThat(queue(scope + "経理部 " + itService, agent)).containsExactly(bobs);
        assertThat(queue(scope + "example.com", agent)).containsExactlyInAnyOrder(alices, bobs);
        assertThat(queue(scope + "アリス 経理部", agent)).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-7")
    void showsNarrowsAndSortsTheQueueByTheReporterOrganization() {
        String suffix = itService.toLowerCase(Locale.ROOT);
        RequestPostProcessor bob = signedIn("bob." + suffix + "@example.com", "ボブ", "CUSTOMER");
        RequestPostProcessor carol = signedIn("carol." + suffix + "@example.com", "キャロル", "CUSTOMER");
        RequestPostProcessor dave = signedIn("dave." + suffix + "@example.com", "デイブ", "CUSTOMER");
        String industries = organization("A 工業 " + itService);
        String trading = organization("B 商事 " + itService);
        join(trading, "bob." + suffix + "@example.com");
        join(trading, "carol." + suffix + "@example.com");
        join(industries, "carol." + suffix + "@example.com");
        String daves = submitAs(itService, typeA, dave);
        String bobs = submitAs(itService, typeA, bob);
        String carols = submitAs(itService, typeA, carol);
        String scope = "itService=" + itService;

        assertThat(get("/api/requests/" + carols, agent))
                .bodyJson()
                .extractingPath("$.reporterOrganizations")
                .isEqualTo(List.of(
                        Map.of("id", industries, "name", "A 工業 " + itService),
                        Map.of("id", trading, "name", "B 商事 " + itService)));
        assertThat(get("/api/requests/" + daves, agent))
                .bodyJson()
                .extractingPath("$.reporterOrganizations")
                .isEqualTo(List.of());
        assertThat(get("/api/requests/" + carols, carol))
                .bodyJson()
                .extractingPath("$.reporterOrganizations")
                .isEqualTo(List.of());
        assertThat(queue(scope + "&organization=" + trading, agent)).containsExactlyInAnyOrder(bobs, carols);
        assertThat(queue(scope + "&organization=" + industries, agent)).containsExactly(carols);
        assertThat(queue(scope + "&organization=" + industries + "&organization=" + trading, agent))
                .containsExactlyInAnyOrder(bobs, carols);
        assertThat(queue(scope + "&organization=" + UUID.randomUUID(), agent)).isEmpty();
        assertThat(queue(scope + "&order=ORGANIZATION", agent)).containsExactly(carols, bobs, daves);
        assertThat(mvc.get().uri("/api/queue?organization=x").with(agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-7")
    void narrowsTheQueueByAgeAndSortsIt() {
        String fresh = submit(itService, typeA);
        String month = submit(itService, typeA);
        String week = submit(itService, typeA);
        assertThat(put("/api/requests/" + fresh + "/priority", Map.of("priority", "LOW"), admin))
                .hasStatusOk();
        assertThat(put("/api/requests/" + week + "/priority", Map.of("priority", "HIGHEST"), admin))
                .hasStatusOk();
        dated(month, "30 days", "20 days");
        dated(week, "7 days", "7 days");
        String scope = "itService=" + itService;

        assertThat(queue(scope + "&createdWithinDays=1", agent)).containsExactly(fresh);
        assertThat(queue(scope + "&createdWithinDays=8", agent)).containsExactlyInAnyOrder(fresh, week);
        assertThat(queue(scope + "&notUpdatedForDays=7", agent)).containsExactlyInAnyOrder(week, month);
        assertThat(queue(scope + "&notUpdatedForDays=8", agent)).containsExactly(month);
        assertThat(queue(scope, agent)).containsExactly(fresh, week, month);
        assertThat(queue(scope + "&order=RECENTLY_UPDATED", agent)).containsExactly(fresh, week, month);
        assertThat(queue(scope + "&order=LEAST_RECENTLY_UPDATED", agent)).containsExactly(month, week, fresh);
        assertThat(queue(scope + "&order=NEWEST", agent)).containsExactly(fresh, week, month);
        assertThat(queue(scope + "&order=OLDEST", agent)).containsExactly(month, week, fresh);
        assertThat(queue(scope + "&order=PRIORITY", agent)).containsExactly(week, month, fresh);
        for (String invalid :
                List.of("createdWithinDays=0", "notUpdatedForDays=366", "createdWithinDays=x", "order=RANDOM")) {
            assertThat(mvc.get().uri("/api/queue?" + invalid).with(agent)).hasStatus(HttpStatus.BAD_REQUEST);
        }
        assertThat(queue(scope + "&createdWithinDays=365&notUpdatedForDays=1", agent))
                .containsExactlyInAnyOrder(week, month);
    }

    @Test
    @Requirement(id = "R69-0-10", value = "キューに出すのは条件に合う依頼のうち 200 件までで、SLA の条件で絞るときも条件に合う依頼から 200 件を出す")
    void showsAtMostTheNewestRequestsThatFit() {
        List<String> keys = IntStream.rangeClosed(0, RequestDesk.QUEUE_LIMIT)
                .mapToObj(i -> submit(itService, typeA))
                .toList();

        List<String> shown = queue("itService=" + itService, agent);

        assertThat(shown).hasSize(RequestDesk.QUEUE_LIMIT).doesNotContain(keys.getFirst());
        assertThat(queue("itService=" + itService + "&sla=ANY&assignee=none", agent))
                .hasSize(RequestDesk.QUEUE_LIMIT);
        roundTheClock(itService);
        age(keys.getFirst(), "30 days");
        assertThat(queue("itService=" + itService + "&sla=BREACHED", agent)).containsExactly(keys.getFirst());
    }

    @Test
    @Requirement(id = "R69-0-6")
    void customersCannotSearchTheQueue() {
        assertThat(mvc.get().uri("/api/queue?itService=" + itService).with(customer))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/queue/filters", customer)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-369", value = "スタッフはキューの絞り込みに名前を付けて保存でき、保存したフィルターは持ち主のもので、共有にするとほかのスタッフも使える")
    void savedFiltersAreKeptForTheirOwnerAndSharedOnRequest() {
        Map<String, Object> filter = filter(List.of(itService), "AT_RISK", "VPN 障害");
        String mine = read(post("/api/queue/filters", saved("自分用", false, filter), agent), "$.id");
        MvcTestResult created = post("/api/queue/filters", saved(" チーム用 ", true, filter), agent);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String team = read(created, "$.id");

        assertThat(get("/api/queue/filters", agent))
                .bodyJson()
                .extractingPath("$[?(@.id == '" + team + "')]")
                .isEqualTo(List.of(Map.of(
                        "id",
                        team,
                        "name",
                        "チーム用",
                        "shared",
                        true,
                        "owner",
                        Map.of("id", agentId, "displayName", "担当者"),
                        "mine",
                        true,
                        "filter",
                        filter)));
        assertThat(readAll(get("/api/queue/filters", agent), "$[*].id")).contains(mine, team);
        assertThat(readAll(get("/api/queue/filters", otherAgent), "$[*].id"))
                .contains(team)
                .doesNotContain(mine);
        assertThat(get("/api/queue/filters", otherAgent))
                .bodyJson()
                .extractingPath("$[?(@.id == '" + team + "')].mine")
                .isEqualTo(List.of(false));
    }

    @Test
    @Requirement(id = "R69-0-370", value = "保存したフィルターを変え、消せるのは持ち主だけ")
    void onlyTheOwnerChangesASavedFilter() {
        Map<String, Object> filter = filter(List.of(itService), "ANY");
        String mine = read(post("/api/queue/filters", saved("非公開", false, filter), agent), "$.id");
        String team = read(post("/api/queue/filters", saved("公開", true, filter), agent), "$.id");
        Map<String, Object> changed = filter(List.of(itService, otherItService), "BREACHED", "再起動");

        assertThat(put("/api/queue/filters/" + team, saved("公開", true, changed), otherAgent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/queue/filters/" + mine, saved("非公開", false, changed), otherAgent))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete("/api/queue/filters/" + team, otherAgent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete("/api/queue/filters/" + mine, otherAgent)).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(put("/api/queue/filters/" + team, saved("公開 (改)", false, changed), agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json(Map.of("name", "公開 (改)", "shared", false, "filter", changed)));
        assertThat(readAll(get("/api/queue/filters", otherAgent), "$[*].id")).doesNotContain(team);

        assertThat(delete("/api/queue/filters/" + mine, agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get("/api/queue/filters", agent), "$[*].id"))
                .doesNotContain(mine)
                .contains(team);
    }

    @Test
    @Requirement(id = "R69-0-371", value = "保存したフィルターの名前は 1〜60 文字で、持ち主ごとに重ならない")
    void savedFiltersNeedAUniqueName() {
        Map<String, Object> filter = filter(List.of(), "ANY");
        String first = read(post("/api/queue/filters", saved("重複", false, filter), agent), "$.id");
        String second = read(post("/api/queue/filters", saved("別名", false, filter), agent), "$.id");

        assertThat(post("/api/queue/filters", saved("重複", true, filter), agent)).hasStatus(HttpStatus.CONFLICT);
        assertThat(put("/api/queue/filters/" + second, saved("重複", false, filter), agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(post("/api/queue/filters", saved("重複", false, filter), otherAgent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/queue/filters", saved("  ", false, filter), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/queue/filters", saved("あ".repeat(61), false, filter), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/queue/filters/" + first, saved("重複", true, filter), agent))
                .hasStatusOk();
    }

    private String organization(String name) {
        return read(post("/api/organizations", Map.of("name", name), admin), "$.id");
    }

    private void join(String organization, String email) {
        assertThat(post("/api/organizations/" + organization + "/members", Map.of("email", email), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    private void createItService(String key) {
        assertThat(post("/api/services", Map.of("key", key, "name", "絞り込み " + key, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    private String createType(String key, String name) {
        return read(
                post(
                        "/api/services/" + key + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    private String submit(String key, String type) {
        return submit(key, type, "依頼", "");
    }

    private String submitAs(String key, String type, RequestPostProcessor as) {
        MvcTestResult created = post(
                "/api/services/" + key + "/requests",
                Map.of("requestTypeId", type, "summary", "依頼", "details", "", "answers", Map.of()),
                as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private String submit(String key, String type, String summary, String details) {
        MvcTestResult created = post(
                "/api/services/" + key + "/requests",
                Map.of("requestTypeId", type, "summary", summary, "details", details, "answers", Map.of()),
                customer);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private void roundTheClock(String key) {
        List<Map<String, String>> everyDay = Arrays.stream(DayOfWeek.values())
                .map(day -> Map.of("day", day.name(), "start", "00:00", "end", "23:59:59"))
                .toList();
        assertThat(put(
                        calendarOf(key),
                        Map.of("timeZone", "UTC", "workingHours", everyDay, "holidays", List.of()),
                        admin))
                .hasStatusOk();
    }

    private void dated(String key, String created, String updated) {
        jdbc.sql("""
                        UPDATE service_requests r
                        SET created_at = now() - CAST(:created AS interval), updated_at = now() - CAST(:updated AS interval)
                        FROM services p
                        WHERE p.id = r.service_id AND p.key || '-' || r.number = :key
                        """)
                .param("created", created)
                .param("updated", updated)
                .param("key", key)
                .update();
    }

    private void age(String key, String interval) {
        jdbc.sql("""
                        UPDATE service_requests r
                        SET created_at = now() - CAST(:interval AS interval)
                        FROM services p
                        WHERE p.id = r.service_id AND p.key || '-' || r.number = :key
                        """).param("interval", interval).param("key", key).update();
    }

    private List<String> queue(String query, RequestPostProcessor as) {
        MvcTestResult result = mvc.get().uri("/api/queue?" + query).with(as).exchange();
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].key");
    }

    private Map<String, Object> filter(List<String> itServices, String sla) {
        return filter(itServices, sla, "");
    }

    private Map<String, Object> filter(List<String> itServices, String sla, String text) {
        return Map.ofEntries(
                Map.entry("itServices", itServices),
                Map.entry("requestTypes", List.of(typeA)),
                Map.entry("workCategories", List.of("INCIDENT")),
                Map.entry("statuses", List.of("WAITING_FOR_SUPPORT", "IN_PROGRESS")),
                Map.entry("priorities", List.of("HIGHEST")),
                Map.entry("assignees", Map.of("me", true, "unassigned", true, "users", List.of(agentId))),
                Map.entry("teams", List.of("019a0000-0000-7000-8000-000000000001")),
                Map.entry(
                        "organizations", text.isEmpty() ? List.of() : List.of("019a0000-0000-7000-8000-000000000002")),
                Map.entry("plans", text.isEmpty() ? List.of() : List.of("019a0000-0000-7000-8000-000000000003")),
                Map.entry("sla", sla),
                Map.entry("labels", List.of("network")),
                Map.entry("text", text),
                Map.entry("reporter", text.isEmpty() ? "" : "アリス"),
                Map.entry("createdWithinDays", 30),
                Map.entry("notUpdatedForDays", text.length() + 1),
                Map.entry("order", text.isEmpty() ? "RECENTLY_UPDATED" : "ORGANIZATION"));
    }

    private static Map<String, Object> saved(String name, boolean shared, Map<String, Object> filter) {
        return Map.of("name", name, "shared", shared, "filter", filter);
    }

    private static Map<String, @Nullable Object> assignee(@Nullable String id) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("assigneeId", id);
        return body;
    }

    private static String json(Map<String, Object> value) {
        return tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(value);
    }
}
