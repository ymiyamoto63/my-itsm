package com.example.backend.platform.team;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class TeamAssignmentApiTest extends ApiTest {

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String supportDeskKey = "";
    private String typeId = "";
    private String first = "";
    private String second = "";
    private String away = "";
    private String secondEmail = "";
    private String firstEmail = "";

    @BeforeEach
    void setUp() {
        String run = UUID.randomUUID().toString().substring(0, 8);
        admin = signedIn("assign.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("assign.agent@example.com", "受付 担当", "AGENT");
        alice = signedIn("assign.alice@example.com", "アリス", "CUSTOMER");
        firstEmail = run + ".first@example.com";
        first = staff(firstEmail, "割当 一郎");
        secondEmail = run + ".second@example.com";
        second = staff(secondEmail, "割当 二郎");
        away = staff(run + ".away@example.com", "割当 不在");
        jdbc.sql("UPDATE users SET deactivated_at = now() WHERE id = :id::uuid")
                .param("id", away)
                .update();
        supportDeskKey = "TA" + run.substring(0, 4).toUpperCase(Locale.ROOT);
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "割り当て", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    void aRoundRobinTeamHandsRequestsToItsActiveMembersInTurn() {
        String team = team("順番", "ROUND_ROBIN");

        assertThat(List.of(handOver(submit("一"), team), handOver(submit("二"), team), handOver(submit("三"), team)))
                .containsExactly(first, second, first);

        String taken = submit("担当者あり");
        String receptionist = idOf("assign.agent@example.com");
        assertThat(put("/api/requests/" + taken + "/assignee", Map.of("assigneeId", receptionist), agent))
                .hasStatusOk();
        assertThat(handOver(taken, team)).isEqualTo(receptionist);

        String key = submit("履歴");
        assertThat(handOver(key, team)).isEqualTo(second);
        assertThat(readAll(get("/api/requests/" + key + "/activity", agent), "$[*].change.type"))
                .containsExactly("TEAM_CHANGED", "ASSIGNEE_CHANGED");
    }

    @Test
    void aFewestOpenTeamHandsARequestToTheMemberWithTheFewestOpenRequests() {
        String team = team("少ない人", "FEWEST_OPEN");
        String busy = submit("忙しい");
        assertThat(put("/api/requests/" + busy + "/assignee", Map.of("assigneeId", first), agent))
                .hasStatusOk();

        String one = submit("一");
        assertThat(handOver(one, team)).isEqualTo(second);
        assertThat(handOver(submit("二"), team)).isEqualTo(first);
        String three = submit("三");
        assertThat(handOver(three, team)).isEqualTo(second);
        assertThat(transition(one, "RESOLVED", agent)).hasStatusOk();
        assertThat(transition(three, "RESOLVED", agent)).hasStatusOk();
        assertThat(handOver(submit("四"), team)).isEqualTo(second);
    }

    @Test
    void aManualTeamOrATeamWithoutActiveMembersLeavesTheRequestUnassigned() {
        String manual = team("手作業", "MANUAL");
        String empty = read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/teams",
                        Map.of(
                                "name",
                                "不在",
                                "memberIds",
                                List.of(away),
                                "assignment",
                                "ROUND_ROBIN",
                                "requestTypeIds",
                                List.of()),
                        admin),
                "$.id");

        assertThat(handOver(submit("一"), manual)).isNull();
        assertThat(handOver(submit("二"), empty)).isNull();
        assertThat(post(
                        "/api/support-desks/" + supportDeskKey + "/teams",
                        Map.of("name", "a", "memberIds", List.of()),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void membersWhoCanNoLongerTakeRequestsDropOutOfTheTeam() {
        String team = team("入れ替わり", "ROUND_ROBIN");
        jdbc.sql("UPDATE users SET role = 'CUSTOMER' WHERE id = :id::uuid")
                .param("id", second)
                .update();

        List<String> members = readAll(
                get("/api/support-desks/" + supportDeskKey + "/teams", agent),
                "$[?(@.id == '" + team + "')].members[*].id");
        assertThat(members).containsExactly(first);
        assertThat(put(
                        "/api/teams/" + team,
                        Map.of(
                                "name",
                                "入れ替わり",
                                "memberIds",
                                members,
                                "assignment",
                                "ROUND_ROBIN",
                                "requestTypeIds",
                                List.of()),
                        admin))
                .hasStatusOk();
        assertThat(List.of(handOver(submit("一"), team), handOver(submit("二"), team)))
                .containsExactly(first, first);
    }

    @Test
    void aMemberWhoNoLongerHandlesTheSupportDeskIsSkipped() {
        String team = team("担当外", "ROUND_ROBIN");
        handOnlyTo(supportDeskKey, List.of("assign.agent@example.com", firstEmail), admin);

        assertThat(List.of(handOver(submit("一"), team), handOver(submit("二"), team)))
                .containsExactly(first, first);
    }

    private String staff(String email, String displayName) {
        signedIn(email, displayName, "AGENT");
        return idOf(email);
    }

    private String team(String name, String assignment) {
        return read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/teams",
                        Map.of(
                                "name",
                                name,
                                "memberIds",
                                List.of(first, second, away),
                                "assignment",
                                assignment,
                                "requestTypeIds",
                                List.of()),
                        admin),
                "$.id");
    }

    private @Nullable String handOver(String key, String team) {
        assertThat(put("/api/requests/" + key + "/team", Map.of("teamId", team), agent))
                .hasStatusOk();
        Map<String, String> assignee = JsonPath.read(body(get("/api/requests/" + key, agent)), "$.assignee");
        return assignee == null ? null : assignee.get("id");
    }

    private String submit(String summary) {
        return read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/requests",
                        Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                        alice),
                "$.key");
    }
}
