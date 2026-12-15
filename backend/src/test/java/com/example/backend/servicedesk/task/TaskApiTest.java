package com.example.backend.servicedesk.task;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.servicedesk.task.application.TaskBoard;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class TaskApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private int run;
    private String itServiceKey = "";
    private String typeId = "";
    private String network = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet();
        admin = signedIn("task.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("task.agent@example.com", "担当 花子", "AGENT");
        signedIn("task.network@example.com", "ネットワーク 太郎", "AGENT");
        alice = signedIn("task.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = "TK" + run;
        typeId = itService(itServiceKey, admin);
        network = team(itServiceKey, "ネットワーク", List.of(idOf("task.network@example.com")), admin);
    }

    @Test
    @Requirement(id = "R69-0-121", value = "エージェントは依頼の作業をタスクに分けてチームと担当者に任せ、未着手・作業中・完了と進め、消せる")
    void agentsSplitARequestIntoTasksForTeams() {
        String key = submit(itServiceKey, typeId, alice);

        MvcTestResult added = add(key, "  回線を開通する  ", network, idOf("task.network@example.com"), agent);
        assertThat(added)
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of(
                        "title", "回線を開通する",
                        "team", Map.of("id", network, "name", "ネットワーク"),
                        "assignee", Map.of("displayName", "ネットワーク 太郎"),
                        "status", "TODO",
                        "createdBy", Map.of("displayName", "担当 花子"))));
        assertThat(added).bodyJson().extractingPath("$.completedAt").isNull();
        String task = read(added, "$.id");
        add(key, "PC を用意する", null, null, agent);

        assertThat(readAll(get(tasksPath(key), agent), "$[*].title")).containsExactly("回線を開通する", "PC を用意する");
        assertThat(get(tasksPath(key), agent))
                .bodyJson()
                .extractingPath("$[1].team")
                .isNull();

        MvcTestResult done = change(key, task, "回線を開通する", network, null, "DONE", agent);
        assertThat(done).hasStatusOk().bodyJson().extractingPath("$.status").isEqualTo("DONE");
        assertThat(done).bodyJson().extractingPath("$.assignee").isNull();
        String completedAt = read(done, "$.completedAt");
        assertThat(read(change(key, task, "回線を開通した", network, null, "DONE", agent), "$.completedAt"))
                .isEqualTo(completedAt);
        MvcTestResult reopened = change(key, task, "回線を開通する", null, null, "IN_PROGRESS", agent);
        assertThat(reopened).bodyJson().extractingPath("$.completedAt").isNull();
        assertThat(reopened).bodyJson().extractingPath("$.team").isNull();

        assertThat(delete(taskPath(key, task), agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get(tasksPath(key), agent), "$[*].title")).containsExactly("PC を用意する");
        assertThat(delete(taskPath(key, task), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(change(key, task, "回線", null, null, "TODO", agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-122", value = "タスクの題名は 200 文字までで、チームはその依頼のサービスのチーム、新しく選ぶ担当者はその依頼を扱えるエージェントに限る")
    void aTaskGoesToATeamAndAnAgentOfTheRequest() {
        String key = submit(itServiceKey, typeId, alice);
        String elsewhere = "TKX" + run;
        itService(elsewhere, admin);
        String otherTeam = team(elsewhere, "よそのチーム", List.of(), admin);

        assertThat(add(key, " ", null, null, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "あ".repeat(200), null, null, agent)).hasStatus(HttpStatus.CREATED);
        assertThat(add(key, "あ".repeat(201), null, null, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "回線", otherTeam, null, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "回線", null, idOf("task.alice@example.com"), agent)).hasStatus(HttpStatus.BAD_REQUEST);

        signedIn("task.outsider." + run + "@example.com", "担当外", "AGENT");
        handOnlyTo(elsewhere, List.of("task.outsider." + run + "@example.com"), admin);
        handOnlyTo(itServiceKey, List.of("task.agent@example.com", "task.network@example.com"), admin);
        assertThat(add(key, "回線", null, idOf("task.outsider." + run + "@example.com"), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);

        String task = read(add(key, "回線", null, null, agent), "$.id");
        assertThat(change(key, task, "回線", otherTeam, null, "TODO", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(change(key, task, "回線", null, idOf("task.outsider." + run + "@example.com"), "TODO", agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(change(key, task, "回線", null, null, "FINISHED", agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-122")
    void aTaskCanBeFinishedAfterItsAssigneeLeavesTheItService() {
        String key = submit(itServiceKey, typeId, alice);
        String taro = idOf("task.network@example.com");
        String task = read(add(key, "回線", network, taro, agent), "$.id");
        handOnlyTo(itServiceKey, List.of("task.agent@example.com"), admin);

        assertThat(change(key, task, "回線", network, taro, "DONE", agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.assignee.displayName")
                .isEqualTo("ネットワーク 太郎");
        String other = read(add(key, "配線", null, null, agent), "$.id");
        assertThat(change(key, other, "配線", null, taro, "TODO", agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-123", value = "1 つの依頼のタスクは 50 件まで")
    void aRequestHoldsALimitedNumberOfTasks() {
        String key = submit(itServiceKey, typeId, alice);
        for (int i = 1; i < TaskBoard.MAX_PER_REQUEST; i++) {
            jdbc.sql("""
                            INSERT INTO request_tasks (request_id, title, status, created_by)
                            SELECT r.id, 'タスク', 'TODO', u.id
                            FROM service_requests r JOIN services p ON p.id = r.service_id, users u
                            WHERE p.key = :key AND u.email = 'task.agent@example.com'
                            """).param("key", itServiceKey).update();
        }
        assertThat(add(key, "最後", null, null, agent)).hasStatus(HttpStatus.CREATED);
        assertThat(add(key, "多すぎる", null, null, agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-124", value = "タスクはその依頼を扱うスタッフだけが見て変えられ、お客様には見えない")
    void onlyStaffWhoHandleTheRequestSeeItsTasks() {
        String key = submit(itServiceKey, typeId, alice);
        String task = read(add(key, "回線", network, null, agent), "$.id");

        assertThat(get(tasksPath(key), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(add(key, "回線", null, null, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(change(key, task, "回線", null, null, "DONE", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(taskPath(key, task), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(tasksPath(itServiceKey + "-999"), agent)).hasStatus(HttpStatus.NOT_FOUND);

        String other = submit(itServiceKey, typeId, alice);
        assertThat(change(other, task, "回線", null, null, "DONE", agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(taskPath(other, task), agent)).hasStatus(HttpStatus.NOT_FOUND);

        String outsider = "task.closed." + run + "@example.com";
        RequestPostProcessor closed = signedIn(outsider, "担当外", "AGENT");
        handOnlyTo(itServiceKey, List.of("task.agent@example.com"), admin);
        assertThat(get(tasksPath(key), closed)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(add(key, "回線", null, null, closed)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(change(key, task, "回線", null, null, "DONE", closed)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(taskPath(key, task), closed)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(read(get(tasksPath(key), agent), "$[0].status")).isEqualTo("TODO");
    }

    @Test
    @Requirement(id = "R69-0-125", value = "スタッフは自分が担当のタスク、自分のチームのタスク、完了したタスクの一覧を見られる")
    void staffSeeTheirOwnTasksAndTheirTeamsTasks() {
        String member = "task.member." + run + "@example.com";
        RequestPostProcessor teamMember = signedIn(member, "チームの " + run, "AGENT");
        setDepartmentRole(itServiceKey, member, "REGULAR");
        String team = team(itServiceKey, "回線 " + run, List.of(idOf(member)), admin);
        String key = submit(itServiceKey, typeId, alice);
        String mine = read(add(key, "自分の作業", null, idOf(member), agent), "$.id");
        add(key, "チームの作業", team, null, agent);
        add(key, "よそのチームの作業", network, null, agent);
        String finished = read(add(key, "終わった作業", team, null, agent), "$.id");
        change(key, finished, "終わった作業", team, null, "DONE", agent);

        assertThat(get("/api/tasks?view=MINE", teamMember))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(List.of(Map.of(
                        "task",
                        Map.of("id", mine, "title", "自分の作業", "status", "TODO"),
                        "requestKey",
                        key,
                        "requestSummary",
                        "新入社員の準備"))));
        assertThat(readAll(get("/api/tasks?view=TEAMS", teamMember), "$[*].task.title"))
                .containsExactly("チームの作業");
        assertThat(readAll(get("/api/tasks?view=DONE", teamMember), "$[*].task.title"))
                .containsExactly("終わった作業");
        assertThat(get("/api/tasks?view=ALL", teamMember)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/tasks?view=MINE", alice)).hasStatus(HttpStatus.FORBIDDEN);

        handOnlyTo(itServiceKey, List.of("task.agent@example.com"), admin);
        assertThat(get("/api/tasks?view=MINE", teamMember)).bodyJson().isEqualTo("[]");
        assertThat(get("/api/tasks?view=TEAMS", teamMember)).bodyJson().isEqualTo("[]");
        assertThat(get("/api/tasks?view=DONE", teamMember)).bodyJson().isEqualTo("[]");
    }

    @Test
    @Requirement(id = "R69-0-126", value = "タスクの担当者になった人にはメールで知らせ、自分で担当者になったときは知らせない")
    void theAssigneeHearsOfANewTaskUnlessTheyTookItThemselves() {
        String assignee = "task.mail." + run + "@example.com";
        RequestPostProcessor them = signedIn(assignee, "通知の " + run, "AGENT");
        setDepartmentRole(itServiceKey, assignee, "REGULAR");
        String key = submit(itServiceKey, typeId, alice);

        String task = read(add(key, "回線を開通する", null, idOf(assignee), agent), "$.id");
        assertThat(mailpit.receivedBy(assignee)).singleElement().satisfies(mail -> {
            assertThat(mail.subject()).isEqualTo("[" + key + "] タスクの担当者になりました: 回線を開通する");
            assertThat(mail.text()).contains("新入社員の準備").contains("/queue/" + key);
        });

        change(key, task, "回線を開通する", null, idOf(assignee), "IN_PROGRESS", agent);
        change(key, task, "回線を開通する", null, null, "IN_PROGRESS", agent);
        change(key, task, "回線を開通する", null, idOf(assignee), "IN_PROGRESS", them);
        add(key, "自分で取る", null, idOf(assignee), them);
        assertThat(mailpit.receivedBy(assignee)).hasSize(1);

        change(key, task, "回線を開通する", null, null, "IN_PROGRESS", agent);
        change(key, task, "回線を開通する", null, idOf(assignee), "IN_PROGRESS", agent);
        assertThat(mailpit.receivedBy(assignee)).hasSize(2);
    }

    private String itService(String key, RequestPostProcessor as) {
        assertThat(post("/api/services", Map.of("key", key, "name", "タスク", "description", ""), as))
                .hasStatus(HttpStatus.CREATED);
        return read(
                post(
                        "/api/services/" + key + "/request-types",
                        Map.of(
                                "name",
                                "入社の準備",
                                "description",
                                "",
                                "workCategory",
                                "SERVICE_REQUEST",
                                "fields",
                                List.of()),
                        as),
                "$.id");
    }

    private String team(String key, String name, List<String> members, RequestPostProcessor as) {
        return read(post(teamsOf(key), Map.of("name", name, "memberIds", members, "assignment", "MANUAL"), as), "$.id");
    }

    private String submit(String key, String type, RequestPostProcessor as) {
        return read(
                post(
                        "/api/services/" + key + "/requests",
                        Map.of("requestTypeId", type, "summary", "新入社員の準備", "details", "", "answers", Map.of()),
                        as),
                "$.key");
    }

    private MvcTestResult add(
            String key, String title, @Nullable String team, @Nullable String assignee, RequestPostProcessor as) {
        return post(tasksPath(key), body(title, team, assignee, null), as);
    }

    private MvcTestResult change(
            String key,
            String task,
            String title,
            @Nullable String team,
            @Nullable String assignee,
            String status,
            RequestPostProcessor as) {
        return put(taskPath(key, task), body(title, team, assignee, status), as);
    }

    private static Map<String, @Nullable Object> body(
            String title, @Nullable String team, @Nullable String assignee, @Nullable String status) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("title", title);
        body.put("teamId", team);
        body.put("assigneeId", assignee);
        if (status != null) {
            body.put("status", status);
        }
        return body;
    }

    private static String tasksPath(String key) {
        return "/api/requests/" + key + "/tasks";
    }

    private static String taskPath(String key, String task) {
        return tasksPath(key) + "/" + task;
    }
}
