package com.example.backend.task;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.task.application.TaskTemplateBook;
import com.example.backend.tenant.domain.TenantId;
import com.jayway.jsonpath.JsonPath;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class TaskTemplateApiTest extends ApiTest {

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
        admin = signedIn("template.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("template.agent@example.com", "担当 花子", "AGENT");
        alice = signedIn("template.alice@example.com", "アリス", "CUSTOMER");
        projectKey = "TT" + run;
        typeId = project(projectKey, admin);
        network = team(projectKey, "ネットワーク", admin);
    }

    @Test
    void everyNewRequestOfATypeStartsWithItsTasks() {
        assertThat(save(
                        projectKey,
                        typeId,
                        List.of(template(" アカウントを作る ", network), template("PC を用意する", null)),
                        admin))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(
                        List.of(Map.of("title", "アカウントを作る", "teamId", network), Map.of("title", "PC を用意する"))));
        assertThat(readAll(get(templatesPath(projectKey, typeId), agent), "$[*].title"))
                .containsExactly("アカウントを作る", "PC を用意する");

        String key = submit(alice);
        MvcTestResult tasks = get("/api/requests/" + key + "/tasks", agent);
        assertThat(readAll(tasks, "$[*].title")).containsExactly("アカウントを作る", "PC を用意する");
        assertThat(tasks).bodyJson().extractingPath("$[0].team.name").isEqualTo("ネットワーク");
        assertThat(tasks).bodyJson().extractingPath("$[0].createdBy").isNull();
        assertThat(tasks).bodyJson().extractingPath("$[0].status").isEqualTo("TODO");

        assertThat(save(projectKey, typeId, List.of(), admin))
                .hasStatusOk()
                .bodyJson()
                .isEqualTo("[]");
        assertThat(get("/api/requests/" + submit(alice) + "/tasks", agent))
                .bodyJson()
                .isEqualTo("[]");
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(get("/api/audit-log?area=PROJECTS", admin)),
                        "$.entries[?(@.subject == '" + projectKey
                                + " / 入社の準備' && @.action == 'REQUEST_TYPE_CHANGED')].changes[*]"))
                .containsExactly(
                        Map.of("field", "tasks", "before", "アカウントを作る (ネットワーク)、PC を用意する", "after", ""),
                        Map.of("field", "tasks", "before", "", "after", "アカウントを作る (ネットワーク)、PC を用意する"));
    }

    @Test
    void onlyAdminsChangeTheTasksOfARequestType() {
        String elsewhere = "TTX" + run;
        String otherType = project(elsewhere, admin);
        String otherTeam = team(elsewhere, "よそ", admin);
        List<Map<String, @Nullable Object>> one = List.of(template("回線", null));

        assertThat(save(projectKey, typeId, List.of(template(" ", null)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(save(projectKey, typeId, List.of(template("回線", otherTeam)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(save(
                        projectKey,
                        typeId,
                        IntStream.rangeClosed(0, TaskTemplateBook.MAX_PER_REQUEST_TYPE)
                                .mapToObj(i -> template("作業 " + i, null))
                                .toList(),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(save(
                        projectKey,
                        typeId,
                        IntStream.range(0, TaskTemplateBook.MAX_PER_REQUEST_TYPE)
                                .mapToObj(i -> template("作業 " + i, null))
                                .toList(),
                        admin))
                .hasStatusOk();
        assertThat(save(projectKey, typeId, one, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(templatesPath(projectKey, typeId), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(save(projectKey, otherType, one, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(templatesPath(projectKey, otherType), agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void theTasksOfAnotherTenantsRequestTypeStayHidden() {
        String slug = "templates" + run;
        TenantId tenant = createTenant(slug);
        RequestPostProcessor theirAdmin = signedInAt(tenant, slug, "template.admin@example.com", "よその管理者", "ADMIN");
        String theirType = project(projectKey, theirAdmin);
        assertThat(save(projectKey, theirType, List.of(template("よその作業", null)), theirAdmin))
                .hasStatusOk();

        assertThat(get(templatesPath(projectKey, theirType), admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(save(projectKey, theirType, List.of(), admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(templatesPath(projectKey, typeId), admin)).bodyJson().isEqualTo("[]");
        assertThat(readAll(get(templatesPath(projectKey, theirType), theirAdmin), "$[*].title"))
                .containsExactly("よその作業");
    }

    @Test
    void aRequestWithUnfinishedTasksCannotBeResolvedByStaff() {
        String key = submit(alice);
        String task = read(post("/api/requests/" + key + "/tasks", Map.of("title", "アカウントを作る"), agent), "$.id");

        assertThat(transition(key, "RESOLVED", agent)).hasStatus(HttpStatus.CONFLICT);
        assertThat(transition(key, "IN_PROGRESS", agent)).hasStatusOk();
        assertThat(read(get("/api/requests/" + key, agent), "$.status.category"))
                .isEqualTo("IN_PROGRESS");

        assertThat(put("/api/requests/" + key + "/tasks/" + task, Map.of("title", "アカウントを作る", "status", "DONE"), agent))
                .hasStatusOk();
        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();
    }

    @Test
    void aBulkResolutionSkipsRequestsWithUnfinishedTasks() {
        String held = submit(alice);
        String free = submit(alice);
        assertThat(post("/api/requests/" + held + "/tasks", Map.of("title", "アカウントを作る"), agent))
                .hasStatus(HttpStatus.CREATED);

        MvcTestResult outcome = post(
                "/api/queue/bulk",
                Map.of("keys", List.of(held, free), "change", Map.of("type", "STATUS", "status", "解決済み")),
                agent);

        assertThat(readAll(outcome, "$.updated")).containsExactly(free);
        assertThat(readAll(outcome, "$.skipped")).containsExactly(held);
        assertThat(read(get("/api/requests/" + held, agent), "$.status.category"))
                .isNotEqualTo("RESOLVED");
    }

    @Test
    void theCustomerMayStillCallTheirRequestSolved() {
        String key = submit(alice);
        assertThat(post("/api/requests/" + key + "/tasks", Map.of("title", "アカウントを作る"), agent))
                .hasStatus(HttpStatus.CREATED);

        assertThat(post("/api/requests/" + key + "/resolve", Map.of(), alice)).hasStatusOk();
        assertThat(read(get("/api/requests/" + key, agent), "$.status.category"))
                .isEqualTo("RESOLVED");
    }

    private String project(String key, RequestPostProcessor as) {
        assertThat(post("/api/projects", Map.of("key", key, "name", "ひな形", "description", ""), as))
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

    private String team(String key, String name, RequestPostProcessor as) {
        return read(
                post(
                        "/api/projects/" + key + "/teams",
                        Map.of(
                                "name",
                                name,
                                "memberIds",
                                List.of(),
                                "assignment",
                                "MANUAL",
                                "requestTypeIds",
                                List.of()),
                        as),
                "$.id");
    }

    private String submit(RequestPostProcessor as) {
        return read(
                post(
                        "/api/projects/" + projectKey + "/requests",
                        Map.of("requestTypeId", typeId, "summary", "新入社員の準備", "details", "", "answers", Map.of()),
                        as),
                "$.key");
    }

    private MvcTestResult save(
            String key, String type, List<Map<String, @Nullable Object>> tasks, RequestPostProcessor as) {
        return put(templatesPath(key, type), Map.of("tasks", tasks), as);
    }

    private static Map<String, @Nullable Object> template(String title, @Nullable String team) {
        Map<String, @Nullable Object> template = new HashMap<>();
        template.put("title", title);
        template.put("teamId", team);
        return template;
    }

    private static String templatesPath(String key, String type) {
        return "/api/projects/" + key + "/request-types/" + type + "/tasks";
    }
}
