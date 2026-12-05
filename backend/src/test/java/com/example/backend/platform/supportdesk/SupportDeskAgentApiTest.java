package com.example.backend.platform.supportdesk;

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

class SupportDeskAgentApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor member;
    private RequestPostProcessor outsider;
    private RequestPostProcessor alice;
    private String supportDeskKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("supportdeskagent.admin@example.com", "管理者", "ADMIN");
        member = signedIn("supportdeskagent.member@example.com", "人事 担当", "AGENT");
        outsider = signedIn("supportdeskagent.outsider@example.com", "IT 担当", "AGENT");
        alice = signedIn("supportdeskagent.alice@example.com", "アリス", "CUSTOMER");
        supportDeskKey = "PG" + RUNS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "人事", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/request-types",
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
    void onlyTheListedAgentsHandleASupportDesk() {
        String key = submit();
        assertThat(get(agentsPath(), admin)).bodyJson().isStrictlyEqualTo("""
                {"access": "ALL_AGENTS", "agents": []}""");
        assertThat(get("/api/requests/" + key, outsider)).hasStatusOk();

        String memberId = idOf("supportdeskagent.member@example.com");
        MvcTestResult saved = put(agentsPath(), Map.of("access", "LISTED", "agentIds", List.of(memberId)), admin);

        assertThat(saved).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"access": "LISTED",
                 "agents": [{"id": "%s", "displayName": "人事 担当", "email": "supportdeskagent.member@example.com"}]}""".formatted(memberId));
        assertThat(get(agentsPath(), admin)).bodyJson().isStrictlyEqualTo(body(saved));

        for (RequestPostProcessor handling : List.of(member, admin)) {
            assertThat(get("/api/requests/" + key, handling)).hasStatusOk();
            assertThat(readAll(queue(handling), "$[*].key")).contains(key);
            assertThat(readAll(sla(key, handling), "$[*].request")).containsExactly(key);
        }
        assertThat(get("/api/requests/" + key, alice)).hasStatusOk();
        assertThat(get("/api/support-desks/" + supportDeskKey, alice)).hasStatusOk();

        assertThat(get("/api/support-desks/" + supportDeskKey, outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/support-desks/" + supportDeskKey + "/request-types", outsider))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/requests/" + key, outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(getEncoded("/api/support-desks/" + supportDeskKey + "/report?days=7", outsider))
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
                        Map.of("assigneeId", idOf("supportdeskagent.outsider@example.com")),
                        member))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/requests/" + key + "/assignee", Map.of("assigneeId", memberId), member))
                .hasStatusOk();
        assertThat(put(
                        "/api/requests/" + key + "/assignee",
                        Map.of("assigneeId", idOf("supportdeskagent.admin@example.com")),
                        member))
                .hasStatusOk();

        MvcTestResult log = get("/api/audit-log?area=SUPPORT_DESKS", admin);
        String changed = "$.entries[?(@.action == 'SUPPORT_DESK_AGENTS_CHANGED' && @.subject == '%s')].changes[*]"
                .formatted(supportDeskKey);
        assertThat(readAll(log, changed + ".field")).containsExactly("agentAccess", "supportDeskAgents");
        assertThat(readAll(log, changed + ".after")).containsExactly("LISTED", "人事 担当");
    }

    private MvcTestResult getEncoded(String path, RequestPostProcessor as) {
        String key = path.replaceFirst("^/api/(support-desks|requests)/", "");
        String escaped = path.substring(0, path.length() - key.length())
                + "%%%02X".formatted((int) key.charAt(0))
                + key.substring(1);
        return mvc.get().uri(URI.create(escaped)).with(as).exchange();
    }

    @Test
    void openingASupportDeskAgainLetsEveryAgentBackIn() {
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
        for (String email : List.of("supportdeskagent.admin@example.com", "supportdeskagent.alice@example.com")) {
            assertThat(put(agentsPath(), Map.of("access", "LISTED", "agentIds", List.of(idOf(email))), admin))
                    .hasStatus(HttpStatus.BAD_REQUEST);
        }
        assertThat(get(agentsPath(), admin)).bodyJson().isStrictlyEqualTo("""
                {"access": "ALL_AGENTS", "agents": []}""");
    }

    @Test
    void onlyAdminsSeeOrChangeWhoHandlesASupportDesk() {
        Map<String, Object> open = Map.of("access", "ALL_AGENTS", "agentIds", List.of());
        assertThat(get(agentsPath(), member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(agentsPath(), open, member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(agentsPath(), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/support-desks/NOPE/agents", admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    private String agentsPath() {
        return "/api/support-desks/" + supportDeskKey + "/agents";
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
                "/api/support-desks/" + supportDeskKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "給与明細が届かない", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
