package com.example.backend.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.example.backend.TestcontainersConfiguration;
import com.example.backend.request.application.ServiceRequests;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.RequestStatus;
import com.jayway.jsonpath.JsonPath;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.json.JsonMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class QueueApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    UserDetailsService users;

    @Autowired
    ServiceRequests requests;

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String agentId = "";
    private String adminId = "";
    private String aliceId = "";
    private String projectKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() throws UnsupportedEncodingException {
        admin = signedIn("queue.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("queue.agent@example.com", "担当者", "AGENT");
        alice = signedIn("queue.alice@example.com", "アリス", "CUSTOMER");
        adminId = idOf("queue.admin@example.com");
        agentId = idOf("queue.agent@example.com");
        aliceId = idOf("queue.alice@example.com");

        projectKey = "Q" + KEYS.incrementAndGet() + "Q";
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "キュー", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult type = post(
                "/api/projects/" + projectKey + "/request-types",
                Map.of("name", "相談", "description", "", "fields", List.of()),
                admin);
        assertThat(type).hasStatus(HttpStatus.CREATED);
        typeId = read(type, "$.id");
    }

    @Test
    void newRequestsWaitUnassignedAtMediumPriority() throws UnsupportedEncodingException {
        MvcTestResult created = submit("PC が動かない");

        assertThat(created).bodyJson().extractingPath("$.priority").isEqualTo("MEDIUM");
        assertThat(created).bodyJson().extractingPath("$.assignee").isNull();
        assertThat(created).bodyJson().extractingPath("$.reporter.displayName").isEqualTo("アリス");
        assertThat(created).bodyJson().extractingPath("$.reporter.id").isEqualTo(aliceId);
        assertThat(created)
                .bodyJson()
                .extractingPath("$.nextStatuses")
                .asArray()
                .containsExactly("IN_PROGRESS", "WAITING_FOR_CUSTOMER", "RESOLVED");
        assertThat(created).bodyJson().extractingPath("$.updatedAt").isEqualTo(read(created, "$.createdAt"));
        assertThat(queue("UNASSIGNED", agent)).contains(read(created, "$.key"));
    }

    @Test
    void agentMovesARequestThroughTheWorkflow() throws UnsupportedEncodingException {
        String key = read(submit("PC が動かない"), "$.key");

        assertThat(transition(key, "IN_PROGRESS", agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status")
                .isEqualTo("IN_PROGRESS");
        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();
        assertThat(queue("DONE", agent)).contains(key);
        assertThat(queue("OPEN", agent)).doesNotContain(key);
        assertThat(transition(key, "CLOSED", admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.nextStatuses")
                .asArray()
                .isEmpty();

        assertThat(activityTypes(key, agent)).containsExactly("STATUS_CHANGED", "STATUS_CHANGED", "STATUS_CHANGED");
        assertThat(activity(key, agent))
                .bodyJson()
                .extractingPath("$[0].change")
                .isEqualTo(Map.of("type", "STATUS_CHANGED", "from", "WAITING_FOR_SUPPORT", "to", "IN_PROGRESS"));
        assertThat(activity(key, agent))
                .bodyJson()
                .extractingPath("$[2].actor.id")
                .isEqualTo(adminId);
    }

    @Test
    void transitionsOutsideTheWorkflowAreRejected() throws UnsupportedEncodingException {
        String key = read(submit("PC が動かない"), "$.key");

        assertThat(transition(key, "CLOSED", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(transition(key, "WAITING_FOR_SUPPORT", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(activityTypes(key, agent)).isEmpty();
    }

    @Test
    void customersCannotHandleRequests() throws UnsupportedEncodingException {
        String key = read(submit("PC が動かない"), "$.key");

        assertThat(transition(key, "RESOLVED", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(key, "assignee", assignee(aliceId), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(key, "priority", Map.of("priority", "HIGH"), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(comment(key, "社内メモ", true, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/queue?view=OPEN").with(alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/staff").with(alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void agentsAssignRequestsToStaffOnly() throws UnsupportedEncodingException {
        String key = read(submit("PC が動かない"), "$.key");

        assertThat(put(key, "assignee", assignee(aliceId), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(key, "assignee", assignee(UUID.randomUUID().toString()), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(put(key, "assignee", assignee(agentId), agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.assignee.displayName")
                .isEqualTo("担当者");
        assertThat(queue("MINE", agent)).contains(key);
        assertThat(queue("MINE", admin)).doesNotContain(key);
        assertThat(queue("UNASSIGNED", agent)).doesNotContain(key);

        assertThat(put(key, "assignee", assignee(agentId), agent)).hasStatusOk();
        assertThat(put(key, "assignee", assignee(adminId), agent)).hasStatusOk();
        assertThat(put(key, "assignee", assignee(null), agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.assignee")
                .isNull();

        MvcTestResult history = activity(key, agent);
        assertThat(activityTypes(key, agent))
                .containsExactly("ASSIGNEE_CHANGED", "ASSIGNEE_CHANGED", "ASSIGNEE_CHANGED");
        assertThat(history).bodyJson().extractingPath("$[0].change.from").isNull();
        assertThat(history)
                .bodyJson()
                .extractingPath("$[0].change.to.displayName")
                .isEqualTo("担当者");
        assertThat(history).bodyJson().extractingPath("$[1].change.from.id").isEqualTo(agentId);
        assertThat(history)
                .bodyJson()
                .extractingPath("$[1].change.to.displayName")
                .isEqualTo("管理者");
        assertThat(history).bodyJson().extractingPath("$[2].change.to").isNull();
    }

    @Test
    void finishedRequestsLeaveTheAssigneesQueue() throws UnsupportedEncodingException {
        String key = read(submit("PC が動かない"), "$.key");
        assertThat(put(key, "assignee", assignee(agentId), agent)).hasStatusOk();

        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();

        assertThat(queue("MINE", agent)).doesNotContain(key);
        assertThat(queue("DONE", agent)).contains(key);
    }

    @Test
    void agentsChangePriority() throws UnsupportedEncodingException {
        String key = read(submit("PC が動かない"), "$.key");

        assertThat(put(key, "priority", Map.of("priority", "HIGHEST"), agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.priority")
                .isEqualTo("HIGHEST");
        assertThat(put(key, "priority", Map.of("priority", "HIGHEST"), agent)).hasStatusOk();
        assertThat(put(key, "priority", Map.of("priority", "URGENT"), agent)).hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(activity(key, agent))
                .bodyJson()
                .extractingPath("$[*].change")
                .isEqualTo(List.of(Map.of("type", "PRIORITY_CHANGED", "from", "MEDIUM", "to", "HIGHEST")));
    }

    @Test
    void customersSeeRepliesButNotInternalNotes() throws UnsupportedEncodingException {
        String key = read(submit("PC が動かない"), "$.key");
        assertThat(put(key, "assignee", assignee(agentId), agent)).hasStatusOk();
        assertThat(put(key, "priority", Map.of("priority", "HIGH"), agent)).hasStatusOk();

        MvcTestResult reply = comment(key, " 再起動してください ", false, agent);
        assertThat(reply).hasStatus(HttpStatus.CREATED);
        assertThat(reply)
                .bodyJson()
                .extractingPath("$.change")
                .isEqualTo(Map.of("type", "COMMENTED", "body", "再起動してください", "internal", false));
        assertThat(reply).bodyJson().extractingPath("$.actor.displayName").isEqualTo("担当者");
        assertThat(comment(key, "ハードウェア故障かも", true, agent)).hasStatus(HttpStatus.CREATED);
        assertThat(transition(key, "WAITING_FOR_CUSTOMER", agent)).hasStatusOk();

        assertThat(activityTypes(key, agent))
                .containsExactly("ASSIGNEE_CHANGED", "PRIORITY_CHANGED", "COMMENTED", "COMMENTED", "STATUS_CHANGED");
        assertThat(activityTypes(key, alice)).containsExactly("COMMENTED", "STATUS_CHANGED");
        assertThat(activity(key, alice))
                .bodyJson()
                .extractingPath("$[0].change.body")
                .isEqualTo("再起動してください");
    }

    @Test
    void commentsNeedABody() throws UnsupportedEncodingException {
        String key = read(submit("PC が動かない"), "$.key");

        assertThat(comment(key, "  ", false, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(comment(key, "あ".repeat(10_001), false, agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void handlingARequestMovesItToTheTopOfTheQueue() throws UnsupportedEncodingException {
        String older = read(submit("古い依頼"), "$.key");
        String newer = read(submit("新しい依頼"), "$.key");
        assertThat(queue("OPEN", agent)).containsSubsequence(newer, older);

        assertThat(comment(older, "確認中です", false, agent)).hasStatus(HttpStatus.CREATED);

        assertThat(queue("OPEN", agent)).containsSubsequence(older, newer);
        assertThat(myRequests()).containsSubsequence(older, newer);
    }

    @Test
    void othersCannotSeeTheActivityOfARequest() throws UnsupportedEncodingException {
        String key = read(submit("PC が動かない"), "$.key");
        RequestPostProcessor bob = signedIn("queue.bob@example.com", "ボブ", "CUSTOMER");

        assertThat(activity(key, bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(comment(projectKey + "-999", "x", false, agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void statusChangeAppliesOnlyFromTheStatusTheChangeWasBasedOn() throws UnsupportedEncodingException {
        RequestKey key = RequestKey.parse(read(submit("PC が動かない"), "$.key"));
        RequestId id = requests.findByKey(key).orElseThrow().id();

        assertThat(requests.changeStatus(id, RequestStatus.IN_PROGRESS, RequestStatus.RESOLVED))
                .isFalse();
        assertThat(requests.changeStatus(id, RequestStatus.WAITING_FOR_SUPPORT, RequestStatus.RESOLVED))
                .isTrue();
        assertThat(requests.findByKey(key).orElseThrow().status()).isEqualTo(RequestStatus.RESOLVED);
    }

    @Test
    void unknownQueueViewIsRejected() {
        assertThat(mvc.get().uri("/api/queue?view=ALL").with(agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void staffListHasAgentsAndAdminsOnly() throws UnsupportedEncodingException {
        MvcTestResult staff = mvc.get().uri("/api/staff").with(agent).exchange();
        List<String> ids = JsonPath.read(staff.getResponse().getContentAsString(StandardCharsets.UTF_8), "$[*].id");

        assertThat(ids).contains(agentId, adminId).doesNotContain(aliceId);
    }

    private MvcTestResult submit(String summary) {
        return post(
                "/api/projects/" + projectKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                alice);
    }

    private MvcTestResult transition(String key, String status, RequestPostProcessor as) {
        return post("/api/requests/" + key + "/transitions", Map.of("status", status), as);
    }

    private MvcTestResult comment(String key, String body, boolean internal, RequestPostProcessor as) {
        return post("/api/requests/" + key + "/comments", Map.of("body", body, "internal", internal), as);
    }

    private static Map<String, @Nullable Object> assignee(@Nullable String id) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("assigneeId", id);
        return body;
    }

    private MvcTestResult activity(String key, RequestPostProcessor as) {
        return mvc.get().uri("/api/requests/" + key + "/activity").with(as).exchange();
    }

    private List<String> activityTypes(String key, RequestPostProcessor as) throws UnsupportedEncodingException {
        return JsonPath.read(
                activity(key, as).getResponse().getContentAsString(StandardCharsets.UTF_8), "$[*].change.type");
    }

    private List<String> queue(String view, RequestPostProcessor as) throws UnsupportedEncodingException {
        MvcTestResult result = mvc.get().uri("/api/queue?view=" + view).with(as).exchange();
        assertThat(result).hasStatusOk();
        return JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), "$[*].key");
    }

    private List<String> myRequests() throws UnsupportedEncodingException {
        MvcTestResult result = mvc.get().uri("/api/requests/mine").with(alice).exchange();
        return JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), "$[*].key");
    }

    private RequestPostProcessor signedIn(String email, String name, String role) {
        jdbc.sql("""
                        INSERT INTO users (email, display_name, password_hash, role)
                        VALUES (:email, :name, 'unused', :role)
                        ON CONFLICT (email) DO NOTHING
                        """)
                .param("email", email)
                .param("name", name)
                .param("role", role)
                .update();
        return user(users.loadUserByUsername(email));
    }

    private String idOf(String email) {
        return jdbc.sql("SELECT id FROM users WHERE email = :email")
                .param("email", email)
                .query(UUID.class)
                .single()
                .toString();
    }

    private MvcTestResult post(String uri, Object body, RequestPostProcessor as) {
        return mvc.post()
                .uri(uri)
                .with(as)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))
                .exchange();
    }

    private MvcTestResult put(String key, String property, Object body, RequestPostProcessor as) {
        return mvc.put()
                .uri("/api/requests/" + key + "/" + property)
                .with(as)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))
                .exchange();
    }

    private static String read(MvcTestResult result, String path) throws UnsupportedEncodingException {
        return JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }
}
