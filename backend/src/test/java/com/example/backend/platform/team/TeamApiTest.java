package com.example.backend.platform.team;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.platform.team.application.TeamDirectory;
import com.jayway.jsonpath.JsonPath;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class TeamApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String supportDeskKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("team.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("team.agent@example.com", "担当 花子", "AGENT");
        signedIn("team.other@example.com", "別の 次郎", "AGENT");
        alice = signedIn("team.alice@example.com", "アリス", "CUSTOMER");
        supportDeskKey = "TM" + RUNS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "チーム", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    void adminsKeepTeamsWithStaffMembersAndTheChangesAreAudited() {
        String network = read(
                create(" ネットワーク ", List.of(idOf("team.agent@example.com"), idOf("team.other@example.com"))), "$.id");
        assertThat(create("アカウント", List.of())).hasStatus(HttpStatus.CREATED);

        assertThat(get(teamsPath(), agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(List.of(
                        Map.of("name", "アカウント", "members", List.of()),
                        Map.of(
                                "id",
                                network,
                                "name",
                                "ネットワーク",
                                "members",
                                List.of(Map.of("displayName", "別の 次郎"), Map.of("displayName", "担当 花子"))))));
        assertThat(create("ネットワーク", List.of())).hasStatus(HttpStatus.CONFLICT);
        assertThat(create("お客様", List.of(idOf("team.alice@example.com")))).hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(put(
                        "/api/teams/" + network,
                        Map.of(
                                "name",
                                "回線",
                                "memberIds",
                                List.of(idOf("team.agent@example.com")),
                                "assignment",
                                "MANUAL",
                                "requestTypeIds",
                                List.of()),
                        admin))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(
                        Map.of("name", "回線", "members", List.of(Map.of("displayName", "担当 花子")))));
        assertThat(put(
                        "/api/teams/" + network,
                        Map.of(
                                "name",
                                "アカウント",
                                "memberIds",
                                List.of(),
                                "assignment",
                                "MANUAL",
                                "requestTypeIds",
                                List.of()),
                        admin))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(put(
                        "/api/teams/" + network,
                        Map.of(
                                "name",
                                "回線",
                                "memberIds",
                                List.of(idOf("team.alice@example.com")),
                                "assignment",
                                "MANUAL",
                                "requestTypeIds",
                                List.of()),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(delete("/api/teams/" + network, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get(teamsPath(), agent), "$[*].name")).containsExactly("アカウント");
        assertThat(delete("/api/teams/" + network, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(
                        "/api/teams/" + network,
                        Map.of(
                                "name",
                                "a",
                                "memberIds",
                                List.of(),
                                "assignment",
                                "MANUAL",
                                "requestTypeIds",
                                List.of()),
                        admin))
                .hasStatus(HttpStatus.NOT_FOUND);

        MvcTestResult log = get("/api/audit-log?area=SUPPORT_DESKS", admin);
        String mine = "$.entries[?(@.subject == '" + supportDeskKey + "')]";
        assertThat(JsonPath.<List<String>>read(body(log), mine + ".action"))
                .containsExactly(
                        "TEAM_DELETED", "TEAM_CHANGED", "TEAM_CREATED", "TEAM_CREATED", "SUPPORT_DESK_CREATED");
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(log),
                        "$.entries[?(@.subject == '" + supportDeskKey + "' && @.action == 'TEAM_CHANGED')].changes[*]"))
                .containsExactly(
                        Map.of("field", "name", "before", "ネットワーク", "after", "回線"),
                        Map.of("field", "teamMembers", "before", "別の 次郎、担当 花子", "after", "担当 花子"));
    }

    @Test
    void teamMembersBelongToTheDepartmentOfTheSupportDesk() {
        handOnlyTo(supportDeskKey, List.of("team.agent@example.com"), admin);
        assertThat(create("部外", List.of(idOf("team.other@example.com")))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create("部内", List.of(idOf("team.agent@example.com")))).hasStatus(HttpStatus.CREATED);

        String department = jdbc.sql("SELECT department_id FROM support_desks WHERE key = :key")
                .param("key", supportDeskKey)
                .query(UUID.class)
                .single()
                .toString();
        assertThat(put(
                        "/api/departments/" + department,
                        Map.of("name", "空の部 " + supportDeskKey, "members", List.of()),
                        admin))
                .hasStatusOk();
        assertThat(readAll(get(teamsPath(), admin), "$[?(@.name == '部内')].members[*]"))
                .isEmpty();
    }

    @Test
    void teamMembersLeaveWhenTheSupportDeskMovesToAnotherDepartment() {
        handOnlyTo(supportDeskKey, List.of("team.agent@example.com"), admin);
        assertThat(create("部内", List.of(idOf("team.agent@example.com")))).hasStatus(HttpStatus.CREATED);
        String other = read(
                post("/api/departments", Map.of("name", "移る先の部 " + supportDeskKey, "members", List.of()), admin),
                "$.id");

        assertThat(put(
                        "/api/support-desks/" + supportDeskKey,
                        Map.of("name", "チーム", "description", "", "departmentId", other),
                        admin))
                .hasStatusOk();

        assertThat(readAll(get(teamsPath(), admin), "$[?(@.name == '部内')].members[*]"))
                .isEmpty();
    }

    @Test
    void teamsHaveLimitsAndOnlyAdminsChangeThem() {
        assertThat(create("", List.of())).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create("あ".repeat(51), List.of())).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create("あ".repeat(50), List.of())).hasStatus(HttpStatus.CREATED);
        assertThat(post(
                        teamsPath(),
                        Map.of(
                                "name",
                                "a",
                                "memberIds",
                                List.of(),
                                "assignment",
                                "MANUAL",
                                "requestTypeIds",
                                List.of()),
                        agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(teamsPath(), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/support-desks/NOPE/teams", agent)).hasStatus(HttpStatus.NOT_FOUND);

        for (int i = 2; i < TeamDirectory.MAX_TEAMS; i++) {
            jdbc.sql("INSERT INTO teams (support_desk_id, name) SELECT id, :name FROM support_desks WHERE key = :key")
                    .param("name", "t" + i)
                    .param("key", supportDeskKey)
                    .update();
        }
        assertThat(create("最後", List.of())).hasStatus(HttpStatus.CREATED);
        assertThat(create("多すぎる", List.of())).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void agentsHandARequestToATeamAndFilterTheQueueByTeam() {
        String network = read(create("ネットワーク", List.of()), "$.id");
        String account = read(create("アカウント", List.of()), "$.id");
        String vpn = submit("VPN");
        String mail = submit("メール");

        assertThat(put("/api/requests/" + vpn + "/team", Map.of("teamId", network), agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.team")
                .isEqualTo(Map.of("id", network, "name", "ネットワーク"));
        assertThat(put("/api/requests/" + mail + "/team", Map.of("teamId", account), agent))
                .hasStatusOk();
        assertThat(readAll(get("/api/queue?supportDesk=" + supportDeskKey + "&team=" + network, agent), "$[*].key"))
                .containsExactly(vpn);
        assertThat(readAll(
                        get(
                                "/api/queue?supportDesk=" + supportDeskKey + "&team=" + network + "&team=" + account,
                                agent),
                        "$[*].key"))
                .containsExactlyInAnyOrder(vpn, mail);

        assertThat(put("/api/requests/" + vpn + "/team", Map.of("teamId", account), agent))
                .hasStatusOk();
        Map<String, @Nullable Object> none = new HashMap<>();
        none.put("teamId", null);
        assertThat(put("/api/requests/" + vpn + "/team", none, agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.team")
                .isNull();
        assertThat(put("/api/requests/" + vpn + "/team", none, agent)).hasStatusOk();
        assertThat(get("/api/requests/" + vpn + "/activity", agent))
                .bodyJson()
                .extractingPath("$[?(@.change.type == 'TEAM_CHANGED')].change")
                .isEqualTo(List.of(
                        teamChanged(null, "ネットワーク"), teamChanged("ネットワーク", "アカウント"), teamChanged("アカウント", null)));
        assertThat(get("/api/requests/" + vpn + "/activity", alice))
                .bodyJson()
                .extractingPath("$[?(@.change.type == 'TEAM_CHANGED')]")
                .isEqualTo(List.of());

        String elsewhere = "TX" + RUNS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", elsewhere, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String foreign = read(
                post(
                        "/api/support-desks/" + elsewhere + "/teams",
                        Map.of(
                                "name",
                                "別",
                                "memberIds",
                                List.of(),
                                "assignment",
                                "MANUAL",
                                "requestTypeIds",
                                List.of()),
                        admin),
                "$.id");
        assertThat(put("/api/requests/" + vpn + "/team", Map.of("teamId", foreign), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/requests/" + mail, alice))
                .bodyJson()
                .extractingPath("$.team")
                .isNull();
        assertThat(put("/api/requests/" + mail + "/team", Map.of("teamId", network), alice))
                .hasStatus(HttpStatus.FORBIDDEN);

        assertThat(delete("/api/teams/" + account, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get("/api/requests/" + mail, agent))
                .bodyJson()
                .extractingPath("$.team")
                .isNull();
    }

    private static Map<String, @Nullable Object> teamChanged(@Nullable String from, @Nullable String to) {
        Map<String, @Nullable Object> change = new HashMap<>();
        change.put("type", "TEAM_CHANGED");
        change.put("from", from);
        change.put("to", to);
        return change;
    }

    private String teamsPath() {
        return "/api/support-desks/" + supportDeskKey + "/teams";
    }

    private MvcTestResult create(String name, List<String> members) {
        return post(
                teamsPath(),
                Map.of("name", name, "memberIds", members, "assignment", "MANUAL", "requestTypeIds", List.of()),
                admin);
    }

    private String submit(String summary) {
        MvcTestResult created = post(
                "/api/support-desks/" + supportDeskKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
