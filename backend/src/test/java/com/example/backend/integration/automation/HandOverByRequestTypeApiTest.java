package com.example.backend.integration.automation;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class HandOverByRequestTypeApiTest extends ApiTest {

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
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "振り分け", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        network = requestType("ネットワーク");
        account = requestType("アカウント");
    }

    @Test
    @Requirement(id = "R65-1-1", value = "リクエストタイプで絞った「依頼が作られたとき」の自動化ルールで、そのリクエストタイプの依頼だけがチームと担当者付きで届く")
    void aRuleHandsRequestsOfOneTypeToATeam() {
        String team = team("回線");
        Map<String, Object> rule = new HashMap<>();
        rule.put("name", "回線へ");
        rule.put("enabled", true);
        rule.put("trigger", "REQUEST_CREATED");
        rule.put(
                "conditions",
                Map.of(
                        "requestTypes",
                        List.of(network),
                        "priorities",
                        List.of(),
                        "statuses",
                        List.of(),
                        "workCategories",
                        List.of(),
                        "labels",
                        List.of(),
                        "assignee",
                        "ANY"));
        rule.put("actions", List.of(Map.of("type", "HAND_OVER", "team", team)));
        assertThat(post("/api/services/" + itServiceKey + "/automation/rules", rule, admin))
                .hasStatus(HttpStatus.CREATED);

        String routed = submit(network, "VPN");
        assertThat(read(get("/api/requests/" + routed, agent), "$.team.id")).isEqualTo(team);
        assertThat(read(get("/api/requests/" + routed, agent), "$.assignee.id"))
                .isEqualTo(idOf("route.agent@example.com"));

        String other = submit(account, "パスワード");
        assertThat(get("/api/requests/" + other, agent))
                .bodyJson()
                .extractingPath("$.team")
                .isNull();
    }

    @Test
    @Requirement(id = "R65-1-2", value = "チームはリクエストタイプを受け持たず、ルールが無ければ依頼はチームに振り分けられない")
    void aTeamAloneDoesNotRouteRequests() {
        String team = team("基盤");
        assertThat(readAll(
                        get("/api/services/" + itServiceKey + "/teams", agent),
                        "$[?(@.id == '" + team + "')].requestTypes"))
                .isEmpty();

        String request = submit(network, "VPN");
        assertThat(get("/api/requests/" + request, agent))
                .bodyJson()
                .extractingPath("$.team")
                .isNull();
    }

    private String team(String name) {
        return read(
                post(
                        teamsOf(itServiceKey),
                        Map.of(
                                "name",
                                name,
                                "memberIds",
                                List.of(idOf("route.agent@example.com")),
                                "assignment",
                                "ROUND_ROBIN"),
                        admin),
                "$.id");
    }

    private String requestType(String name) {
        return read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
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
