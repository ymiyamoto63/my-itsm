package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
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
    private String supportDesk = "";
    private String otherSupportDesk = "";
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

        supportDesk = "F" + run + "A";
        otherSupportDesk = "F" + run + "B";
        createSupportDesk(supportDesk);
        createSupportDesk(otherSupportDesk);
        typeA = createType(supportDesk, "種類 A");
        typeB = createType(supportDesk, "種類 B");
        typeC = createType(otherSupportDesk, "種類 C");
    }

    @Test
    void narrowsTheQueueByEveryCondition() {
        String unassigned = submit(supportDesk, typeA);
        String assigned = submit(supportDesk, typeB);
        String resolved = submit(otherSupportDesk, typeC);
        assertThat(put("/api/requests/" + assigned + "/assignee", assignee(agentId), admin))
                .hasStatusOk();
        assertThat(put("/api/requests/" + assigned + "/priority", Map.of("priority", "HIGH"), admin))
                .hasStatusOk();
        assertThat(transition(resolved, "RESOLVED", admin)).hasStatusOk();
        String both = "supportDesk=" + supportDesk + "&supportDesk=" + otherSupportDesk;

        assertThat(queue(both, agent)).containsExactlyInAnyOrder(unassigned, assigned, resolved);
        assertThat(queue("supportDesk=" + supportDesk, agent)).containsExactlyInAnyOrder(unassigned, assigned);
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
    void narrowsTheQueueBySla() {
        roundTheClock(supportDesk);
        String fresh = submit(supportDesk, typeA);
        String atRisk = submit(supportDesk, typeA);
        String breached = submit(supportDesk, typeA);
        age(atRisk, "3 hours 30 minutes");
        age(breached, "30 days");

        assertThat(queue("supportDesk=" + supportDesk, agent)).containsExactlyInAnyOrder(fresh, atRisk, breached);
        assertThat(queue("supportDesk=" + supportDesk + "&sla=ANY", agent))
                .containsExactlyInAnyOrder(fresh, atRisk, breached);
        assertThat(queue("supportDesk=" + supportDesk + "&sla=AT_RISK", agent)).containsExactly(atRisk);
        assertThat(queue("supportDesk=" + supportDesk + "&sla=BREACHED", agent)).containsExactly(breached);
    }

    @Test
    void findsRequestsByEveryWordInTheirKeySummaryDetailsOrComments() {
        String vpn = submit(supportDesk, typeA, "VPN につながらない", "自宅から 100% 失敗する");
        String printer = submit(supportDesk, typeA, "プリンターが紙詰まり", "3 階の_共有機");
        String commented = submit(supportDesk, typeA, "依頼", "");
        assertThat(post(
                        "/api/requests/" + commented + "/comments",
                        Map.of("body", "ＶＰＮ の証明書を更新しました", "internal", true),
                        agent))
                .hasStatus(HttpStatus.CREATED);
        String scope = "supportDesk=" + supportDesk + "&text=";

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
    void narrowsTheQueueByReporterOrTheirOrganization() {
        RequestPostProcessor bob = signedIn("filter.bob@example.com", "ボブ 経理", "CUSTOMER");
        String organization = read(post("/api/organizations", Map.of("name", "経理部 " + supportDesk), admin), "$.id");
        assertThat(post(
                        "/api/organizations/" + organization + "/members",
                        Map.of("email", "filter.bob@example.com"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        String alices = submit(supportDesk, typeA);
        String bobs = submitAs(supportDesk, typeA, bob);
        String scope = "supportDesk=" + supportDesk + "&reporter=";

        assertThat(queue(scope + "ありす", agent)).isEmpty();
        assertThat(queue(scope + "アリス", agent)).containsExactly(alices);
        assertThat(queue(scope + "FILTER.BOB@", agent)).containsExactly(bobs);
        assertThat(queue(scope + "経理部 " + supportDesk, agent)).containsExactly(bobs);
        assertThat(queue(scope + "example.com", agent)).containsExactlyInAnyOrder(alices, bobs);
        assertThat(queue(scope + "アリス 経理部", agent)).isEmpty();
    }

    @Test
    void showsNarrowsAndSortsTheQueueByTheReporterOrganization() {
        String suffix = supportDesk.toLowerCase(Locale.ROOT);
        RequestPostProcessor bob = signedIn("bob." + suffix + "@example.com", "ボブ", "CUSTOMER");
        RequestPostProcessor carol = signedIn("carol." + suffix + "@example.com", "キャロル", "CUSTOMER");
        String industries = organization("A 工業 " + supportDesk);
        String trading = organization("B 商事 " + supportDesk);
        join(trading, "bob." + suffix + "@example.com");
        join(trading, "carol." + suffix + "@example.com");
        join(industries, "carol." + suffix + "@example.com");
        String alices = submit(supportDesk, typeA);
        String bobs = submitAs(supportDesk, typeA, bob);
        String carols = submitAs(supportDesk, typeA, carol);
        String scope = "supportDesk=" + supportDesk;

        assertThat(get("/api/requests/" + carols, agent))
                .bodyJson()
                .extractingPath("$.reporterOrganizations")
                .isEqualTo(List.of(
                        Map.of("id", industries, "name", "A 工業 " + supportDesk),
                        Map.of("id", trading, "name", "B 商事 " + supportDesk)));
        assertThat(get("/api/requests/" + alices, agent))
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
        assertThat(queue(scope + "&order=ORGANIZATION", agent)).containsExactly(carols, bobs, alices);
        assertThat(mvc.get().uri("/api/queue?organization=x").with(agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void narrowsTheQueueByAgeAndSortsIt() {
        String fresh = submit(supportDesk, typeA);
        String month = submit(supportDesk, typeA);
        String week = submit(supportDesk, typeA);
        assertThat(put("/api/requests/" + fresh + "/priority", Map.of("priority", "LOW"), admin))
                .hasStatusOk();
        assertThat(put("/api/requests/" + week + "/priority", Map.of("priority", "HIGHEST"), admin))
                .hasStatusOk();
        dated(month, "30 days", "20 days");
        dated(week, "7 days", "7 days");
        String scope = "supportDesk=" + supportDesk;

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
    void showsAtMostTheNewestRequestsThatFit() {
        List<String> keys = IntStream.rangeClosed(0, RequestDesk.QUEUE_LIMIT)
                .mapToObj(i -> submit(supportDesk, typeA))
                .toList();

        List<String> shown = queue("supportDesk=" + supportDesk, agent);

        assertThat(shown).hasSize(RequestDesk.QUEUE_LIMIT).doesNotContain(keys.getFirst());
        assertThat(queue("supportDesk=" + supportDesk + "&sla=ANY&assignee=none", agent))
                .hasSize(RequestDesk.QUEUE_LIMIT);
        roundTheClock(supportDesk);
        age(keys.getFirst(), "30 days");
        assertThat(queue("supportDesk=" + supportDesk + "&sla=BREACHED", agent)).containsExactly(keys.getFirst());
    }

    @Test
    void customersCannotSearchTheQueue() {
        assertThat(mvc.get().uri("/api/queue?supportDesk=" + supportDesk).with(customer))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/queue/filters", customer)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void savedFiltersAreKeptForTheirOwnerAndSharedOnRequest() {
        Map<String, Object> filter = filter(List.of(supportDesk), "AT_RISK", "VPN 障害");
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
    void onlyTheOwnerChangesASavedFilter() {
        Map<String, Object> filter = filter(List.of(supportDesk), "ANY");
        String mine = read(post("/api/queue/filters", saved("非公開", false, filter), agent), "$.id");
        String team = read(post("/api/queue/filters", saved("公開", true, filter), agent), "$.id");
        Map<String, Object> changed = filter(List.of(supportDesk, otherSupportDesk), "BREACHED", "再起動");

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

    private void createSupportDesk(String key) {
        assertThat(post("/api/support-desks", Map.of("key", key, "name", "絞り込み " + key, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    private String createType(String key, String name) {
        return read(
                post(
                        "/api/support-desks/" + key + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    private String submit(String key, String type) {
        return submit(key, type, "依頼", "");
    }

    private String submitAs(String key, String type, RequestPostProcessor as) {
        MvcTestResult created = post(
                "/api/support-desks/" + key + "/requests",
                Map.of("requestTypeId", type, "summary", "依頼", "details", "", "answers", Map.of()),
                as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private String submit(String key, String type, String summary, String details) {
        MvcTestResult created = post(
                "/api/support-desks/" + key + "/requests",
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
                        "/api/support-desks/" + key + "/calendar",
                        Map.of("timeZone", "UTC", "workingHours", everyDay, "holidays", List.of()),
                        admin))
                .hasStatusOk();
    }

    private void dated(String key, String created, String updated) {
        jdbc.sql("""
                        UPDATE service_requests r
                        SET created_at = now() - CAST(:created AS interval), updated_at = now() - CAST(:updated AS interval)
                        FROM support_desks p
                        WHERE p.id = r.support_desk_id AND p.key || '-' || r.number = :key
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
                        FROM support_desks p
                        WHERE p.id = r.support_desk_id AND p.key || '-' || r.number = :key
                        """).param("interval", interval).param("key", key).update();
    }

    private List<String> queue(String query, RequestPostProcessor as) {
        MvcTestResult result = mvc.get().uri("/api/queue?" + query).with(as).exchange();
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].key");
    }

    private Map<String, Object> filter(List<String> supportDesks, String sla) {
        return filter(supportDesks, sla, "");
    }

    private Map<String, Object> filter(List<String> supportDesks, String sla, String text) {
        return Map.ofEntries(
                Map.entry("supportDesks", supportDesks),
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
