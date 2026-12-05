package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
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
    private String supportDeskKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("sla.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("sla.agent@example.com", "担当者", "AGENT");
        alice = signedIn("sla.alice@example.com", "アリス", "CUSTOMER");

        supportDeskKey = "S" + KEYS.incrementAndGet() + "S";
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "SLA", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult type = post(
                "/api/support-desks/" + supportDeskKey + "/request-types",
                Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                admin);
        typeId = read(type, "$.id");
    }

    @Test
    void newSupportDeskGetsTheStandardGoals() {
        assertThat(get(goalsUri(), admin)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                        {"goals": [
                          {"metric": "FIRST_RESPONSE", "priority": "HIGHEST", "targetMinutes": 30},
                          {"metric": "FIRST_RESPONSE", "priority": "HIGH", "targetMinutes": 60},
                          {"metric": "FIRST_RESPONSE", "priority": "MEDIUM", "targetMinutes": 240},
                          {"metric": "FIRST_RESPONSE", "priority": "LOW", "targetMinutes": 480},
                          {"metric": "FIRST_RESPONSE", "priority": "LOWEST", "targetMinutes": 960},
                          {"metric": "RESOLUTION", "priority": "HIGHEST", "targetMinutes": 240},
                          {"metric": "RESOLUTION", "priority": "HIGH", "targetMinutes": 480},
                          {"metric": "RESOLUTION", "priority": "MEDIUM", "targetMinutes": 960},
                          {"metric": "RESOLUTION", "priority": "LOW", "targetMinutes": 2400},
                          {"metric": "RESOLUTION", "priority": "LOWEST", "targetMinutes": 4800}]}
                        """);
    }

    @Test
    void adminReplacesTheGoals() {
        Map<String, Object> goals =
                Map.of("goals", List.of(goal("RESOLUTION", "MEDIUM", 600), goal("FIRST_RESPONSE", "MEDIUM", 90)));
        String expected = """
                {"goals": [
                  {"metric": "FIRST_RESPONSE", "priority": "MEDIUM", "targetMinutes": 90},
                  {"metric": "RESOLUTION", "priority": "MEDIUM", "targetMinutes": 600}]}
                """;

        assertThat(put(goalsUri(), goals, admin)).hasStatusOk().bodyJson().isStrictlyEqualTo(expected);
        assertThat(get(goalsUri(), admin)).bodyJson().isStrictlyEqualTo(expected);
    }

    @Test
    void invalidGoalsAreRejected() {
        assertThat(put(goalsUri(), Map.of("goals", List.of(goal("RESOLUTION", "MEDIUM", 0))), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        goalsUri(),
                        Map.of("goals", List.of(goal("RESOLUTION", "MEDIUM", 60), goal("RESOLUTION", "MEDIUM", 90))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(goalsUri(), Map.of("goals", List.of(goal("SPEED", "MEDIUM", 60))), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(goalsUri(), admin))
                .bodyJson()
                .extractingPath("$.goals.length()")
                .isEqualTo(10);
    }

    @Test
    void onlyAdminsSeeAndChangeTheGoals() {
        assertThat(get(goalsUri(), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(goalsUri(), Map.of("goals", List.of()), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/support-desks/NOPE/sla-goals", admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void clocksFollowTheRequest() {
        String first = submit();
        String second = submit();

        assertThat(sla(agent, second, first, "XX-1")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                        [{"request": "%s",
                          "clocks": [
                            {"metric": "FIRST_RESPONSE", "phase": "RUNNING", "goalMinutes": 240},
                            {"metric": "RESOLUTION", "phase": "RUNNING", "goalMinutes": 960}]},
                         {"request": "%s"}]
                        """.formatted(
                        second, first));

        assertThat(post("/api/requests/" + first + "/comments", Map.of("body", "確認します", "internal", false), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(transition(first, "WAITING_FOR_CUSTOMER", agent)).hasStatusOk();

        assertThat(sla(agent, first)).bodyJson().isLenientlyEqualTo("""
                        [{"clocks": [
                            {"metric": "FIRST_RESPONSE", "phase": "STOPPED"},
                            {"metric": "RESOLUTION", "phase": "PAUSED"}]}]
                        """);
    }

    @Test
    void aReplyOfAParticipatingCustomerIsNotAFirstResponse() {
        RequestPostProcessor bob = signedIn("sla.bob@example.com", "ボブ", "CUSTOMER");
        String key = submit();
        assertThat(post("/api/requests/" + key + "/participants", Map.of("email", "sla.bob@example.com"), alice))
                .hasStatusOk();
        assertThat(post("/api/requests/" + key + "/replies", Map.of("body", "私も困っています"), bob))
                .hasStatus(HttpStatus.CREATED);

        assertThat(sla(agent, key)).bodyJson().isLenientlyEqualTo("""
                        [{"clocks": [{"metric": "FIRST_RESPONSE", "phase": "RUNNING"}, {"metric": "RESOLUTION"}]}]
                        """);
    }

    @Test
    void clocksAreForStaffOnly() {
        String key = submit();

        assertThat(sla(alice, key)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(sla(agent, "bad")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void atMostTwoHundredRequestsAtOnce() {
        String key = submit();
        String[] tooMany = IntStream.rangeClosed(1, 201).mapToObj(i -> key).toArray(String[]::new);

        assertThat(sla(agent, tooMany)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(sla(agent, Arrays.copyOf(tooMany, 200))).hasStatusOk();
    }

    @Test
    void aRequestTypeOverridesSomeGoalsAndFollowsTheSupportDeskForTheRest() {
        String other = read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/request-types",
                        Map.of("name", "障害", "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                        admin),
                "$.id");
        String typeGoals = "/api/support-desks/" + supportDeskKey + "/request-types/" + typeId + "/sla-goals";
        assertThat(get(typeGoals, admin)).bodyJson().isStrictlyEqualTo("""
                {"goals": []}""");

        String overridden = """
                {"goals": [{"metric": "RESOLUTION", "priority": "MEDIUM", "targetMinutes": 120}]}""";
        assertThat(put(typeGoals, Map.of("goals", List.of(goal("RESOLUTION", "MEDIUM", 120))), admin))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo(overridden);
        assertThat(get(typeGoals, admin)).bodyJson().isStrictlyEqualTo(overridden);
        assertThat(sla(agent, submit())).bodyJson().isLenientlyEqualTo("""
                [{"clocks": [
                    {"metric": "FIRST_RESPONSE", "goalMinutes": 240},
                    {"metric": "RESOLUTION", "goalMinutes": 120}]}]
                """);
        assertThat(sla(agent, submit(other))).bodyJson().isLenientlyEqualTo("""
                [{"clocks": [
                    {"metric": "FIRST_RESPONSE", "goalMinutes": 240},
                    {"metric": "RESOLUTION", "goalMinutes": 960}]}]
                """);

        MvcTestResult log = get("/api/audit-log?area=SUPPORT_DESKS", admin);
        assertThat(readAll(log, "$.entries[?(@.action == 'SLA_GOALS_CHANGED')].subject"))
                .contains(supportDeskKey + " / 相談");
    }

    @Test
    void requestTypeGoalsAreForAdminsAndTheirOwnSupportDesk() {
        String typeGoals = "/api/support-desks/" + supportDeskKey + "/request-types/" + typeId + "/sla-goals";
        assertThat(get(typeGoals, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(typeGoals, Map.of("goals", List.of()), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/support-desks/IT/request-types/" + typeId + "/sla-goals", admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(
                        "/api/support-desks/IT/request-types/" + typeId + "/sla-goals",
                        Map.of("goals", List.of(goal("RESOLUTION", "MEDIUM", 120))),
                        admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(typeGoals, Map.of("goals", List.of(goal("RESOLUTION", "MEDIUM", 0))), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    private String submit() {
        return submit(typeId);
    }

    private String submit(String type) {
        MvcTestResult created = post(
                "/api/support-desks/" + supportDeskKey + "/requests",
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

    private String goalsUri() {
        return "/api/support-desks/" + supportDeskKey + "/sla-goals";
    }

    private static Map<String, Object> goal(String metric, String priority, int minutes) {
        return Map.of("metric", metric, "priority", priority, "targetMinutes", minutes);
    }
}
