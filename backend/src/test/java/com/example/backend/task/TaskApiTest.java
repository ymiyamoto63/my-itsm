package com.example.backend.task;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.task.application.TaskBoard;
import com.example.backend.tenant.domain.TenantId;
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
    private String projectKey = "";
    private String typeId = "";
    private String network = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet();
        admin = signedIn("task.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("task.agent@example.com", "担当 花子", "AGENT");
        signedIn("task.network@example.com", "ネットワーク 太郎", "AGENT");
        alice = signedIn("task.alice@example.com", "アリス", "CUSTOMER");
        projectKey = "TK" + run;
        typeId = project(projectKey, admin);
        network = team(projectKey, "ネットワーク", List.of(idOf("task.network@example.com")), admin);
    }

    @Test
    void agentsSplitARequestIntoTasksForTeams() {
        String key = submit(projectKey, typeId, alice);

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
    void aTaskGoesToATeamAndAnAgentOfTheRequest() {
        String key = submit(projectKey, typeId, alice);
        String elsewhere = "TKX" + run;
        project(elsewhere, admin);
        String otherTeam = team(elsewhere, "よそのチーム", List.of(), admin);

        assertThat(add(key, " ", null, null, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "あ".repeat(200), null, null, agent)).hasStatus(HttpStatus.CREATED);
        assertThat(add(key, "あ".repeat(201), null, null, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "回線", otherTeam, null, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "回線", null, idOf("task.alice@example.com"), agent)).hasStatus(HttpStatus.BAD_REQUEST);

        signedIn("task.outsider." + run + "@example.com", "担当外", "AGENT");
        handOnlyTo(elsewhere, List.of("task.outsider." + run + "@example.com"), admin);
        handOnlyTo(projectKey, List.of("task.agent@example.com", "task.network@example.com"), admin);
        assertThat(add(key, "回線", null, idOf("task.outsider." + run + "@example.com"), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);

        String branchAgent = "task.branch." + run + "@example.com";
        signedIn(branchAgent, "支店の担当", "AGENT");
        serviceAccountOnlyFor("タスクの拠点 " + run, List.of(branchAgent), admin);
        assertThat(add(key, "回線", null, idOf(branchAgent), agent)).hasStatus(HttpStatus.BAD_REQUEST);

        String task = read(add(key, "回線", null, null, agent), "$.id");
        assertThat(change(key, task, "回線", otherTeam, null, "TODO", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(change(key, task, "回線", null, idOf(branchAgent), "TODO", agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(change(key, task, "回線", null, null, "FINISHED", agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aTaskCanBeFinishedAfterItsAssigneeLeavesTheProject() {
        String key = submit(projectKey, typeId, alice);
        String taro = idOf("task.network@example.com");
        String task = read(add(key, "回線", network, taro, agent), "$.id");
        handOnlyTo(projectKey, List.of("task.agent@example.com"), admin);

        assertThat(change(key, task, "回線", network, taro, "DONE", agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.assignee.displayName")
                .isEqualTo("ネットワーク 太郎");
        String other = read(add(key, "配線", null, null, agent), "$.id");
        assertThat(change(key, other, "配線", null, taro, "TODO", agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aRequestHoldsALimitedNumberOfTasks() {
        String key = submit(projectKey, typeId, alice);
        for (int i = 1; i < TaskBoard.MAX_PER_REQUEST; i++) {
            jdbc.sql("""
                            INSERT INTO request_tasks (request_id, title, status, created_by)
                            SELECT r.id, 'タスク', 'TODO', u.id
                            FROM service_requests r JOIN service_projects p ON p.id = r.project_id, users u
                            WHERE p.key = :key AND u.email = 'task.agent@example.com'
                            """).param("key", projectKey).update();
        }
        assertThat(add(key, "最後", null, null, agent)).hasStatus(HttpStatus.CREATED);
        assertThat(add(key, "多すぎる", null, null, agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void onlyStaffWhoHandleTheRequestSeeItsTasks() {
        String key = submit(projectKey, typeId, alice);
        String task = read(add(key, "回線", network, null, agent), "$.id");

        assertThat(get(tasksPath(key), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(add(key, "回線", null, null, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(change(key, task, "回線", null, null, "DONE", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(taskPath(key, task), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(tasksPath(projectKey + "-999"), agent)).hasStatus(HttpStatus.NOT_FOUND);

        String other = submit(projectKey, typeId, alice);
        assertThat(change(other, task, "回線", null, null, "DONE", agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(taskPath(other, task), agent)).hasStatus(HttpStatus.NOT_FOUND);

        String outsider = "task.closed." + run + "@example.com";
        RequestPostProcessor closed = signedIn(outsider, "担当外", "AGENT");
        handOnlyTo(projectKey, List.of("task.agent@example.com"), admin);
        assertThat(get(tasksPath(key), closed)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(add(key, "回線", null, null, closed)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(change(key, task, "回線", null, null, "DONE", closed)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(taskPath(key, task), closed)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(read(get(tasksPath(key), agent), "$[0].status")).isEqualTo("TODO");
    }

    @Test
    void tasksOfAnotherServiceAccountStayHidden() {
        String branchAgent = "task.sa." + run + "@example.com";
        RequestPostProcessor branch = signedIn(branchAgent, "支店の担当", "AGENT");
        serviceAccountOnlyFor("タスクの支店 " + run, List.of(branchAgent), admin);
        String key = submit(projectKey, typeId, alice);
        String task = read(add(key, "本社の作業", null, null, agent), "$.id");

        assertThat(get(tasksPath(key), branch)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(change(key, task, "支店から", null, null, "DONE", branch)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(taskPath(key, task), branch)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(read(get(tasksPath(key), agent), "$[0].title")).isEqualTo("本社の作業");
    }

    @Test
    void tasksOfAnotherTenantStayHidden() {
        String slug = "tasks" + run;
        TenantId tenant = createTenant(slug);
        RequestPostProcessor theirAdmin = signedInAt(tenant, slug, "task.admin@example.com", "よその管理者", "ADMIN");
        String theirType = project(projectKey, theirAdmin);
        String theirKey = submit(projectKey, theirType, theirAdmin);
        String theirTask = read(add(theirKey, "よその作業", null, null, theirAdmin), "$.id");
        String ourKey = submit(projectKey, typeId, alice);

        assertThat(theirKey).isEqualTo(ourKey);
        assertThat(get(tasksPath(ourKey), admin)).hasStatusOk().bodyJson().isEqualTo("[]");
        assertThat(change(ourKey, theirTask, "書き換え", null, null, "DONE", admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(taskPath(ourKey, theirTask), admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(add(ourKey, "回線", null, idOf("task.admin@example.com"), admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(get(tasksPath(theirKey), theirAdmin))
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(List.of(Map.of("title", "よその作業", "status", "TODO"))));
    }

    @Test
    void staffSeeTheirOwnTasksAndTheirTeamsTasks() {
        String member = "task.member." + run + "@example.com";
        RequestPostProcessor teamMember = signedIn(member, "チームの " + run, "AGENT");
        String team = team(projectKey, "回線 " + run, List.of(idOf(member)), admin);
        String key = submit(projectKey, typeId, alice);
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

        handOnlyTo(projectKey, List.of("task.agent@example.com"), admin);
        assertThat(get("/api/tasks?view=MINE", teamMember)).bodyJson().isEqualTo("[]");
        assertThat(get("/api/tasks?view=TEAMS", teamMember)).bodyJson().isEqualTo("[]");
        assertThat(get("/api/tasks?view=DONE", teamMember)).bodyJson().isEqualTo("[]");
    }

    @Test
    void theListLeavesOutTasksOfAnotherServiceAccount() {
        String branchAgent = "task.list." + run + "@example.com";
        RequestPostProcessor branch = signedIn(branchAgent, "支店の担当", "AGENT");
        String team = team(projectKey, "支店も入るチーム " + run, List.of(idOf(branchAgent)), admin);
        serviceAccountOnlyFor("タスクの一覧の支店 " + run, List.of(branchAgent), admin);
        String key = submit(projectKey, typeId, alice);
        add(key, "本社の作業", team, null, agent);

        assertThat(get("/api/tasks?view=TEAMS", branch)).bodyJson().isEqualTo("[]");
    }

    @Test
    void theAssigneeHearsOfANewTaskUnlessTheyTookItThemselves() {
        String assignee = "task.mail." + run + "@example.com";
        RequestPostProcessor them = signedIn(assignee, "通知の " + run, "AGENT");
        String key = submit(projectKey, typeId, alice);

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

    private String project(String key, RequestPostProcessor as) {
        assertThat(post("/api/projects", Map.of("key", key, "name", "タスク", "description", ""), as))
                .hasStatus(HttpStatus.CREATED);
        return read(
                post(
                        "/api/projects/" + key + "/request-types",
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
        return read(
                post(
                        "/api/projects/" + key + "/teams",
                        Map.of("name", name, "memberIds", members, "assignment", "MANUAL", "requestTypeIds", List.of()),
                        as),
                "$.id");
    }

    private String submit(String key, String type, RequestPostProcessor as) {
        return read(
                post(
                        "/api/projects/" + key + "/requests",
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
