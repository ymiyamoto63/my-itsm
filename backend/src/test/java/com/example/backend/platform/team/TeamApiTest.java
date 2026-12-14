package com.example.backend.platform.team;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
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
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("team.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("team.agent@example.com", "担当 花子", "AGENT");
        signedIn("team.other@example.com", "別の 次郎", "AGENT");
        alice = signedIn("team.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = "TM" + RUNS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "チーム", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-200", value = "責任者と管理者はチームを作り、名前・メンバー・割り当て方を変え、消せ、その変更は監査ログに残る")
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
                                "MANUAL"),
                        admin))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(
                        Map.of("name", "回線", "members", List.of(Map.of("displayName", "担当 花子")))));
        assertThat(put(
                        "/api/teams/" + network,
                        Map.of("name", "アカウント", "memberIds", List.of(), "assignment", "MANUAL"),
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
                                "MANUAL"),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(delete("/api/teams/" + network, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get(teamsPath(), agent), "$[*].name")).containsExactly("アカウント");
        assertThat(delete("/api/teams/" + network, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(
                        "/api/teams/" + network,
                        Map.of("name", "a", "memberIds", List.of(), "assignment", "MANUAL"),
                        admin))
                .hasStatus(HttpStatus.NOT_FOUND);

        MvcTestResult log = get("/api/audit-log?area=USERS", admin);
        String department = jdbc.sql(
                        "SELECT d.name FROM services s JOIN departments d ON d.id = s.department_id WHERE s.key = :key")
                .param("key", itServiceKey)
                .query(String.class)
                .single();
        String mine = "$.entries[?(@.subject == '" + department + "')]";
        assertThat(JsonPath.<List<String>>read(body(log), mine + ".action"))
                .containsExactly("TEAM_DELETED", "TEAM_CHANGED", "TEAM_CREATED", "TEAM_CREATED");
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(log),
                        "$.entries[?(@.subject == '" + department + "' && @.action == 'TEAM_CHANGED')].changes[*]"))
                .containsExactly(
                        Map.of("field", "name", "before", "ネットワーク", "after", "回線"),
                        Map.of("field", "teamMembers", "before", "別の 次郎、担当 花子", "after", "担当 花子"));
    }

    @Test
    @Requirement(id = "R69-0-201", value = "チームのメンバーは主管部の所属者だけで、所属から外れた人はチームからも外れ、所属に戻ってもチームには戻らない")
    void teamMembersBelongToTheDepartmentOfTheItServiceAndLeaveItForGood() {
        handOnlyTo(itServiceKey, List.of("team.agent@example.com"), admin);
        assertThat(create("部外", List.of(idOf("team.other@example.com")))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create("部内", List.of(idOf("team.agent@example.com")))).hasStatus(HttpStatus.CREATED);

        String department = jdbc.sql("SELECT department_id FROM services WHERE key = :key")
                .param("key", itServiceKey)
                .query(UUID.class)
                .single()
                .toString();
        assertThat(put(
                        "/api/departments/" + department,
                        Map.of("name", "空の部 " + itServiceKey, "members", List.of()),
                        admin))
                .hasStatusOk();
        assertThat(readAll(get(teamsPath(), admin), "$[?(@.name == '部内')].members[*]"))
                .isEmpty();
        assertThat(put(
                        "/api/departments/" + department,
                        Map.of(
                                "name",
                                "戻った部 " + itServiceKey,
                                "members",
                                List.of(Map.of("userId", idOf("team.agent@example.com"), "role", "REGULAR"))),
                        admin))
                .hasStatusOk();
        assertThat(readAll(get(teamsPath(), admin), "$[?(@.name == '部内')].members[*]"))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-202", value = "チームの名前は 1〜50 文字で主管部の中で重ならず、1 つの主管部のチームは 50 個、1 つのチームのメンバーは 100 人まで")
    void teamsHaveLimitsAndOnlyAdminsChangeThem() {
        assertThat(create("", List.of())).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create("あ".repeat(51), List.of())).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create("あ".repeat(50), List.of())).hasStatus(HttpStatus.CREATED);
        assertThat(post(
                        teamsOf(itServiceKey),
                        Map.of("name", "a", "memberIds", List.of(), "assignment", "MANUAL"),
                        agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(teamsPath(), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/services/NOPE/teams", agent)).hasStatus(HttpStatus.NOT_FOUND);

        for (int i = 2; i < TeamDirectory.MAX_TEAMS; i++) {
            jdbc.sql(
                            "INSERT INTO teams (department_id, name) SELECT department_id, :name FROM services WHERE key = :key")
                    .param("name", "t" + i)
                    .param("key", itServiceKey)
                    .update();
        }
        assertThat(create("最後", List.of())).hasStatus(HttpStatus.CREATED);
        assertThat(create("多すぎる", List.of())).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-205", value = "古い画面から付けたチームの変更は、その間にほかの人がチームを変えていれば拒む")
    void aTeamChangeMadeFromAStaleViewOfTheTeamIsRefused() {
        String network = read(create("回線", List.of()), "$.id");
        String account = read(create("権限", List.of()), "$.id");
        String team = "/api/requests/" + submit("VPN") + "/team";
        Map<String, @Nullable Object> noTeam = new HashMap<>();
        noTeam.put("teamId", null);

        assertThat(put(team, Map.of("teamId", network, "seen", noTeam), agent)).hasStatusOk();
        assertThat(put(team, Map.of("teamId", account, "seen", noTeam), agent)).hasStatus(HttpStatus.CONFLICT);
        assertThat(put(team, Map.of("teamId", account, "seen", Map.of("teamId", network)), agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.team.id")
                .isEqualTo(account);
    }

    @Test
    @Requirement(id = "R69-0-204", value = "エージェントは依頼に主管部のチームを付け外しでき、キューをチームで絞れ、チームの変更は活動に残り、お客様には見せない")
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
        assertThat(readAll(get("/api/queue?itService=" + itServiceKey + "&team=" + network, agent), "$[*].key"))
                .containsExactly(vpn);
        assertThat(readAll(
                        get("/api/queue?itService=" + itServiceKey + "&team=" + network + "&team=" + account, agent),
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
        assertThat(post("/api/services", Map.of("key", elsewhere, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String foreign = read(
                post(teamsOf(elsewhere), Map.of("name", "別", "memberIds", List.of(), "assignment", "MANUAL"), admin),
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

    @Test
    @Requirement(id = "R69-0-203", value = "チームは主管部のすべてのサービスの依頼を受け持ち、サービスがほかの主管部に移るとそのサービスでは選べなくなる")
    void aTeamServesEveryServiceOfItsDepartment() {
        String teams = teamsOf(itServiceKey);
        String department = teams.substring("/api/departments/".length(), teams.length() - "/teams".length());
        String sibling = "TS" + RUNS.incrementAndGet();
        assertThat(post(
                        "/api/services",
                        Map.of("key", sibling, "name", "隣", "description", "", "departmentId", department),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        String shared =
                read(post(teams, Map.of("name", "共通", "memberIds", List.of(), "assignment", "MANUAL"), admin), "$.id");

        assertThat(readAll(get("/api/services/" + sibling + "/teams", agent), "$[*].id"))
                .containsExactly(shared);
        assertThat(readAll(get(teams, agent), "$[*].id")).containsExactly(shared);

        String other =
                read(post("/api/departments", Map.of("name", "隣の移る先 " + sibling, "members", List.of()), admin), "$.id");
        assertThat(put(
                        "/api/services/" + sibling,
                        Map.of("name", "隣", "description", "", "departmentId", other, "repliesNeedApproval", false),
                        admin))
                .hasStatusOk();

        assertThat(readAll(get("/api/services/" + sibling + "/teams", agent), "$[*].id"))
                .isEmpty();
        assertThat(get("/api/departments/" + UUID.randomUUID() + "/teams", agent))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-206", value = "サービスをほかの主管部に移すと、終わっていない依頼とタスクから元のチームを外し、終わった依頼とタスクには残す")
    void movingAServiceToAnotherDepartmentTakesTheOldTeamOnlyOffUnfinishedWork() {
        String team = read(
                post(
                        teamsOf(itServiceKey),
                        Map.of("name", "移る前", "memberIds", List.of(), "assignment", "MANUAL"),
                        admin),
                "$.id");
        String open = submit("まだ開いている");
        String resolved = submit("解決した");
        assertThat(put("/api/requests/" + open + "/team", Map.of("teamId", team), agent))
                .hasStatusOk();
        assertThat(put("/api/requests/" + resolved + "/team", Map.of("teamId", team), agent))
                .hasStatusOk();
        jdbc.sql("""
                        UPDATE service_requests r SET status_id = status.id
                        FROM services s, workflow_statuses status
                        WHERE s.id = r.service_id AND status.service_id = s.id AND status.category = 'RESOLVED'
                          AND s.key || '-' || r.number = :key
                        """).param("key", resolved).update();
        for (String status : List.of("TODO", "DONE")) {
            jdbc.sql("""
                            INSERT INTO request_tasks (request_id, title, team_id, status, created_by, completed_at)
                            SELECT r.id, :status, CAST(:team AS uuid), :status, r.reporter_id, CASE WHEN :status = 'DONE' THEN now() END
                            FROM service_requests r JOIN services s ON s.id = r.service_id
                            WHERE s.key || '-' || r.number = :key
                            """)
                    .param("status", status)
                    .param("team", team)
                    .param("key", open)
                    .update();
        }
        jdbc.sql("""
                        INSERT INTO request_type_tasks (request_type_id, position, title, team_id)
                        VALUES (CAST(:type AS uuid), 0, '準備', CAST(:team AS uuid))
                        """).param("type", typeId).param("team", team).update();

        String other = read(
                post("/api/departments", Map.of("name", "移る先 " + itServiceKey, "members", List.of()), admin), "$.id");
        assertThat(put(
                        "/api/services/" + itServiceKey,
                        Map.of("name", "チーム", "description", "", "departmentId", other, "repliesNeedApproval", false),
                        admin))
                .hasStatusOk();

        assertThat(get("/api/requests/" + open, admin))
                .bodyJson()
                .extractingPath("$.team")
                .isNull();
        assertThat(get("/api/requests/" + open + "/activity", admin))
                .bodyJson()
                .extractingPath("$[-1:].change")
                .isEqualTo(List.of(teamChanged("移る前", null)));
        assertThat(get("/api/requests/" + resolved, admin))
                .bodyJson()
                .extractingPath("$.team.name")
                .isEqualTo("移る前");
        assertThat(jdbc.sql("""
                        SELECT k.status || ' ' || coalesce(t.name, '-') FROM request_tasks k
                        JOIN service_requests r ON r.id = k.request_id JOIN services s ON s.id = r.service_id
                        LEFT JOIN teams t ON t.id = k.team_id
                        WHERE s.key || '-' || r.number = :key
                        """).param("key", open).query(String.class).list())
                .containsExactlyInAnyOrder("TODO -", "DONE 移る前");
        assertThat(jdbc.sql("SELECT count(team_id) FROM request_type_tasks WHERE request_type_id = CAST(:type AS uuid)")
                        .param("type", typeId)
                        .query(Long.class)
                        .single())
                .isZero();
    }

    private static Map<String, @Nullable Object> teamChanged(@Nullable String from, @Nullable String to) {
        Map<String, @Nullable Object> change = new HashMap<>();
        change.put("type", "TEAM_CHANGED");
        change.put("from", from);
        change.put("to", to);
        return change;
    }

    private String teamsPath() {
        return "/api/services/" + itServiceKey + "/teams";
    }

    private MvcTestResult create(String name, List<String> members) {
        return post(teamsOf(itServiceKey), Map.of("name", name, "memberIds", members, "assignment", "MANUAL"), admin);
    }

    private String submit(String summary) {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
