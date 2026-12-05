package com.example.backend.platform.team;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class TeamRoutingApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String itServiceKey = "";
    private String network = "";
    private String account = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("route.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("route.agent@example.com", "振分 花子", "AGENT");
        alice = signedIn("route.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = "TR" + RUNS.incrementAndGet();
        createItService(itServiceKey);
        network = requestType(itServiceKey, "ネットワーク");
        account = requestType(itServiceKey, "アカウント");
    }

    @Test
    void aRequestOfAHandledTypeArrivesWithItsTeamAndAnAssignee() {
        String team = read(team("回線", List.of(network), "ROUND_ROBIN"), "$.id");
        assertThat(get("/api/services/" + itServiceKey + "/teams", agent))
                .bodyJson()
                .extractingPath("$[0].requestTypes[*].name")
                .isEqualTo(List.of("ネットワーク"));

        String routed = submit(network, "VPN");
        assertThat(get("/api/requests/" + routed, agent))
                .bodyJson()
                .extractingPath("$.team.id")
                .isEqualTo(team);
        assertThat(JsonPath.<String>read(body(get("/api/requests/" + routed, agent)), "$.assignee.id"))
                .isEqualTo(idOf("route.agent@example.com"));
        assertThat(readAll(
                        get("/api/requests/" + routed + "/activity", agent),
                        "$[?(@.change.type == 'TEAM_CHANGED')].actor.name"))
                .containsExactly("リクエストタイプの担当チーム");

        String other = submit(account, "パスワード");
        assertThat(get("/api/requests/" + other, agent))
                .bodyJson()
                .extractingPath("$.team")
                .isNull();
    }

    @Test
    void aRequestTypeHasOneTeamAndOnlyFromItsOwnItService() {
        String first = read(team("回線", List.of(network), "MANUAL"), "$.id");
        assertThat(team("基盤", List.of(network, account), "MANUAL")).hasStatus(HttpStatus.CREATED);
        assertThat(readAll(
                        get("/api/services/" + itServiceKey + "/teams", agent),
                        "$[?(@.id == '" + first + "')].requestTypes[*].id"))
                .isEmpty();

        assertThat(put(
                        "/api/teams/" + first,
                        Map.of(
                                "name",
                                "回線",
                                "memberIds",
                                List.of(),
                                "assignment",
                                "MANUAL",
                                "requestTypeIds",
                                List.of(account)),
                        admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.requestTypes[*].name")
                .isEqualTo(List.of("アカウント"));

        String elsewhere = "TQ" + RUNS.incrementAndGet();
        createItService(elsewhere);
        String foreign = requestType(elsewhere, "別");
        assertThat(team("外", List.of(foreign), "MANUAL")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get("/api/services/" + itServiceKey + "/teams", agent), "$[*].name"))
                .containsExactly("回線", "基盤");

        MvcTestResult log = get("/api/audit-log?area=USERS", admin);
        String department = jdbc.sql(
                        "SELECT d.name FROM services s JOIN departments d ON d.id = s.department_id WHERE s.key = :key")
                .param("key", itServiceKey)
                .query(String.class)
                .single();
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(log),
                        "$.entries[?(@.subject == '" + department + "')].changes[?(@.field == 'requestTypes')]"))
                .contains(Map.of("field", "requestTypes", "before", "", "after", "振り分け: アカウント、振り分け: ネットワーク"));
    }

    private MvcTestResult team(String name, List<String> types, String assignment) {
        return post(
                teamsOf(itServiceKey),
                Map.of(
                        "name",
                        name,
                        "memberIds",
                        List.of(idOf("route.agent@example.com")),
                        "assignment",
                        assignment,
                        "requestTypeIds",
                        types),
                admin);
    }

    private void createItService(String key) {
        assertThat(post("/api/services", Map.of("key", key, "name", "振り分け", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    private String requestType(String key, String name) {
        return read(
                post(
                        "/api/services/" + key + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    private String submit(String type, String summary) {
        return read(
                post(
                        "/api/services/" + itServiceKey + "/requests",
                        Map.of("requestTypeId", type, "summary", summary, "details", "", "answers", Map.of()),
                        alice),
                "$.key");
    }
}
