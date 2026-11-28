package com.example.backend.request;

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
    private String projectKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("sla.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("sla.agent@example.com", "担当者", "AGENT");
        alice = signedIn("sla.alice@example.com", "アリス", "CUSTOMER");

        projectKey = "S" + KEYS.incrementAndGet() + "S";
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "SLA", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult type = post(
                "/api/projects/" + projectKey + "/request-types",
                Map.of("name", "相談", "description", "", "fields", List.of()),
                admin);
        typeId = read(type, "$.id");
    }

    @Test
    void newProjectGetsTheStandardGoals() {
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
        assertThat(get("/api/projects/NOPE/sla-goals", admin)).hasStatus(HttpStatus.NOT_FOUND);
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
        assertThat(post("/api/requests/" + first + "/transitions", Map.of("status", "WAITING_FOR_CUSTOMER"), agent))
                .hasStatusOk();

        assertThat(sla(agent, first)).bodyJson().isLenientlyEqualTo("""
                        [{"clocks": [
                            {"metric": "FIRST_RESPONSE", "phase": "STOPPED"},
                            {"metric": "RESOLUTION", "phase": "PAUSED"}]}]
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

    private String submit() {
        MvcTestResult created = post(
                "/api/projects/" + projectKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "PC が動かない", "details", "", "answers", Map.of()),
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
        return "/api/projects/" + projectKey + "/sla-goals";
    }

    private static Map<String, Object> goal(String metric, String priority, int minutes) {
        return Map.of("metric", metric, "priority", priority, "targetMinutes", minutes);
    }
}
