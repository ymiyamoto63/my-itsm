package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class SlaApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("sla.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("sla.agent@example.com", "担当者", "AGENT");
        alice = signedIn("sla.alice@example.com", "アリス", "CUSTOMER");

        itServiceKey = "S" + KEYS.incrementAndGet() + "S";
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "SLA", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult type = post(
                "/api/services/" + itServiceKey + "/request-types",
                Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                admin);
        typeId = read(type, "$.id");
    }

    @Test
    @Requirement(id = "R69-0-104")
    void clocksFollowTheRequest() {
        String first = submit();
        String second = submit();

        assertThat(sla(agent, second, first, "XX-1")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                        [{"request": "%s",
                          "clocks": [
                            {"metric": "初回応答", "phase": "RUNNING", "goalMinutes": 240},
                            {"metric": "解決", "phase": "RUNNING", "goalMinutes": 960}]},
                         {"request": "%s"}]
                        """.formatted(
                        second, first));

        assertThat(post("/api/requests/" + first + "/comments", Map.of("body", "確認します", "internal", false), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(transition(first, "WAITING_FOR_CUSTOMER", agent)).hasStatusOk();

        assertThat(sla(agent, first)).bodyJson().isLenientlyEqualTo("""
                        [{"clocks": [
                            {"metric": "初回応答", "phase": "STOPPED"},
                            {"metric": "解決", "phase": "PAUSED"}]}]
                        """);
    }

    @Test
    @Requirement(id = "R69-0-103")
    void aReplyOfAParticipatingCustomerIsNotAFirstResponse() {
        RequestPostProcessor bob = signedIn("sla.bob@example.com", "ボブ", "CUSTOMER");
        inOneCompany("sla.alice@example.com", "sla.bob@example.com");
        String key = submit();
        assertThat(post("/api/requests/" + key + "/participants", Map.of("email", "sla.bob@example.com"), alice))
                .hasStatusOk();
        assertThat(post("/api/requests/" + key + "/replies", Map.of("body", "私も困っています"), bob))
                .hasStatus(HttpStatus.CREATED);

        assertThat(sla(agent, key)).bodyJson().isLenientlyEqualTo("""
                        [{"clocks": [{"metric": "初回応答", "phase": "RUNNING"}, {"metric": "解決"}]}]
                        """);
    }

    @Test
    void clocksAreForStaffOnly() {
        String key = submit();

        assertThat(sla(alice, key)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(sla(agent, "bad")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-29", value = "スタッフが一度に SLA の状態を見られる依頼は 200 件まで")
    void atMostTwoHundredRequestsAtOnce() {
        String key = submit();
        String[] tooMany = IntStream.rangeClosed(1, 201).mapToObj(i -> key).toArray(String[]::new);

        assertThat(sla(agent, tooMany)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(sla(agent, Arrays.copyOf(tooMany, 200))).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-108")
    void aRequestTypeOverridesSomeGoalsAndFollowsTheItServiceForTheRest() {
        String other = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "障害", "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                        admin),
                "$.id");
        String typeGoals = "/api/services/" + itServiceKey + "/request-types/" + typeId + "/sla-goals";
        assertThat(get(typeGoals, admin)).bodyJson().isStrictlyEqualTo("""
                {"goals": []}""");

        String overridden = """
                {"goals": [{"metricId": "%s", "priority": "MEDIUM", "targetMinutes": 120}]}""".formatted(resolution());
        assertThat(put(typeGoals, Map.of("goals", List.of(goal(resolution(), "MEDIUM", 120))), admin))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo(overridden);
        assertThat(get(typeGoals, admin)).bodyJson().isStrictlyEqualTo(overridden);
        assertThat(sla(agent, submit())).bodyJson().isLenientlyEqualTo("""
                [{"clocks": [
                    {"metric": "初回応答", "goalMinutes": 240},
                    {"metric": "解決", "goalMinutes": 120}]}]
                """);
        assertThat(sla(agent, submit(other))).bodyJson().isLenientlyEqualTo("""
                [{"clocks": [
                    {"metric": "初回応答", "goalMinutes": 240},
                    {"metric": "解決", "goalMinutes": 960}]}]
                """);

        MvcTestResult log = get("/api/audit-log?area=SERVICES", admin);
        assertThat(readAll(log, "$.entries[?(@.action == 'SLA_GOALS_CHANGED')].subject"))
                .contains(itServiceKey + " / 相談");
    }

    @Test
    @Requirement(id = "R69-0-375", value = "リクエストタイプの SLA の目標を変えられるのは、管理者とそのサービスの主管部の責任者だけ")
    void requestTypeGoalsAreChangedByAdminsAndLeadsInTheirOwnItService() {
        String typeGoals = "/api/services/" + itServiceKey + "/request-types/" + typeId + "/sla-goals";
        assertThat(get(typeGoals, agent)).hasStatusOk();
        assertThat(put(typeGoals, Map.of("goals", List.of()), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/services/IT/request-types/" + typeId + "/sla-goals", admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(
                        "/api/services/IT/request-types/" + typeId + "/sla-goals",
                        Map.of("goals", List.of(goal(resolution(), "MEDIUM", 120))),
                        admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(typeGoals, Map.of("goals", List.of(goal(resolution(), "MEDIUM", 0))), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        typeGoals,
                        Map.of("goals", List.of(goal(resolution(), "MEDIUM", 60), goal(resolution(), "MEDIUM", 90))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(typeGoals, Map.of("goals", List.of(goal(otherServicesMetric(), "MEDIUM", 60))), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(typeGoals, admin)).bodyJson().isStrictlyEqualTo("""
                {"goals": []}""");
    }

    private String submit() {
        return submit(typeId);
    }

    private String submit(String type) {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", type, "summary", "PC が動かない", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private MvcTestResult sla(RequestPostProcessor as, String... keys) {
        return mvc.get()
                .uri("/api/sla?requests=" + String.join(",", keys))
                .with(as)
                .exchange();
    }

    private String resolution() {
        return metricIdOf(itServiceKey, "解決");
    }

    private String otherServicesMetric() {
        String other = "S" + KEYS.incrementAndGet() + "S";
        assertThat(post("/api/services", Map.of("key", other, "name", "別の SLA", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        return metricIdOf(other, "解決");
    }

    private String metricIdOf(String key, String name) {
        List<String> ids = readAll(
                get("/api/services/" + key + "/sla-metrics", admin), "$.metrics[?(@.name == '" + name + "')].id");
        return ids.getFirst();
    }

    private static Map<String, Object> goal(String metricId, String priority, int minutes) {
        return Map.of("metricId", metricId, "priority", priority, "targetMinutes", minutes);
    }
}
