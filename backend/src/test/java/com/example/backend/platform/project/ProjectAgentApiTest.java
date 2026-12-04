package com.example.backend.platform.project;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ProjectAgentApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor member;
    private RequestPostProcessor outsider;
    private RequestPostProcessor alice;
    private String projectKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("projectagent.admin@example.com", "管理者", "ADMIN");
        member = signedIn("projectagent.member@example.com", "人事 担当", "AGENT");
        outsider = signedIn("projectagent.outsider@example.com", "IT 担当", "AGENT");
        alice = signedIn("projectagent.alice@example.com", "アリス", "CUSTOMER");
        projectKey = "PG" + RUNS.incrementAndGet();
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "人事", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/projects/" + projectKey + "/request-types",
                        Map.of(
                                "name",
                                "給与の相談",
                                "description",
                                "",
                                "workCategory",
                                "SERVICE_REQUEST",
                                "fields",
                                List.of()),
                        admin),
                "$.id");
    }

    @Test
    void onlyTheListedAgentsHandleAProject() {
        String key = submit();
        assertThat(get(agentsPath(), admin)).bodyJson().isStrictlyEqualTo("""
                {"access": "ALL_AGENTS", "agents": []}""");
        assertThat(get("/api/requests/" + key, outsider)).hasStatusOk();

        String memberId = idOf("projectagent.member@example.com");
        MvcTestResult saved = put(agentsPath(), Map.of("access", "LISTED", "agentIds", List.of(memberId)), admin);

        assertThat(saved).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"access": "LISTED",
                 "agents": [{"id": "%s", "displayName": "人事 担当", "email": "projectagent.member@example.com"}]}""".formatted(memberId));
        assertThat(get(agentsPath(), admin)).bodyJson().isStrictlyEqualTo(body(saved));

        for (RequestPostProcessor handling : List.of(member, admin)) {
            assertThat(get("/api/requests/" + key, handling)).hasStatusOk();
            assertThat(readAll(queue(handling), "$[*].key")).contains(key);
            assertThat(readAll(sla(key, handling), "$[*].request")).containsExactly(key);
        }
        assertThat(get("/api/requests/" + key, alice)).hasStatusOk();
        assertThat(get("/api/projects/" + projectKey, alice)).hasStatusOk();

        assertThat(get("/api/projects/" + projectKey, outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/projects/" + projectKey + "/request-types", outsider))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/requests/" + key, outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(getEncoded("/api/projects/" + projectKey + "/report?days=7", outsider))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(getEncoded("/api/requests/" + key, outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(getEncoded("/api/requests/" + key, member)).hasStatusOk();
        assertThat(get("/api/requests/" + key + "/activity", outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "見えないはず"), outsider))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(queue(outsider), "$[*].key")).doesNotContain(key);
        assertThat(readAll(sla(key, outsider), "$[*]")).isEmpty();
        assertThat(post(
                        "/api/queue/bulk",
                        Map.of("keys", List.of(key), "change", Map.of("type", "LABEL", "label", "見えない")),
                        outsider))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get("/api/requests/" + key, member), "$.labels[*]")).isEmpty();
        assertThat(put(
                        "/api/requests/" + key + "/assignee",
                        Map.of("assigneeId", idOf("projectagent.outsider@example.com")),
                        member))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/requests/" + key + "/assignee", Map.of("assigneeId", memberId), member))
                .hasStatusOk();
        assertThat(put(
                        "/api/requests/" + key + "/assignee",
                        Map.of("assigneeId", idOf("projectagent.admin@example.com")),
                        member))
                .hasStatusOk();

        MvcTestResult log = get("/api/audit-log?area=PROJECTS", admin);
        String changed = "$.entries[?(@.action == 'PROJECT_AGENTS_CHANGED' && @.subject == '%s')].changes[*]"
                .formatted(projectKey);
        assertThat(readAll(log, changed + ".field")).containsExactly("agentAccess", "projectAgents");
        assertThat(readAll(log, changed + ".after")).containsExactly("LISTED", "人事 担当");
    }

    private MvcTestResult getEncoded(String path, RequestPostProcessor as) {
        String key = path.replaceFirst("^/api/(projects|requests)/", "");
        String escaped = path.substring(0, path.length() - key.length())
                + "%%%02X".formatted((int) key.charAt(0))
                + key.substring(1);
        return mvc.get().uri(URI.create(escaped)).with(as).exchange();
    }

    @Test
    void openingAProjectAgainLetsEveryAgentBackIn() {
        String key = submit();
        assertThat(put(agentsPath(), Map.of("access", "LISTED", "agentIds", List.of()), admin))
                .hasStatusOk();
        assertThat(get("/api/requests/" + key, outsider)).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(put(agentsPath(), Map.of("access", "ALL_AGENTS", "agentIds", List.of()), admin))
                .hasStatusOk();

        assertThat(get("/api/requests/" + key, outsider)).hasStatusOk();
        assertThat(readAll(queue(outsider), "$[*].key")).contains(key);
    }

    @Test
    void onlyAgentsCanBeListed() {
        for (String email : List.of("projectagent.admin@example.com", "projectagent.alice@example.com")) {
            assertThat(put(agentsPath(), Map.of("access", "LISTED", "agentIds", List.of(idOf(email))), admin))
                    .hasStatus(HttpStatus.BAD_REQUEST);
        }
        assertThat(get(agentsPath(), admin)).bodyJson().isStrictlyEqualTo("""
                {"access": "ALL_AGENTS", "agents": []}""");
    }

    @Test
    void onlyAdminsSeeOrChangeWhoHandlesAProject() {
        Map<String, Object> open = Map.of("access", "ALL_AGENTS", "agentIds", List.of());
        assertThat(get(agentsPath(), member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(agentsPath(), open, member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(agentsPath(), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/projects/NOPE/agents", admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    private String agentsPath() {
        return "/api/projects/" + projectKey + "/agents";
    }

    private MvcTestResult queue(RequestPostProcessor as) {
        return mvc.get()
                .uri("/api/queue")
                .param("status", "WAITING_FOR_SUPPORT")
                .with(as)
                .exchange();
    }

    private MvcTestResult sla(String key, RequestPostProcessor as) {
        return mvc.get().uri("/api/sla").param("requests", key).with(as).exchange();
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/projects/" + projectKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "給与明細が届かない", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
