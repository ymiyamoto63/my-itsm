package com.example.backend.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.example.backend.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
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
class RequestApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    UserDetailsService users;

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private RequestPostProcessor bob;

    private String projectKey = "";
    private String typeId = "";
    private String appFieldId = "";
    private String impactFieldId = "";

    @BeforeEach
    void setUp() throws UnsupportedEncodingException {
        admin = signedIn("request.admin@example.com", "ADMIN");
        agent = signedIn("request.agent@example.com", "AGENT");
        alice = signedIn("request.alice@example.com", "CUSTOMER");
        bob = signedIn("request.bob@example.com", "CUSTOMER");

        projectKey = "R" + KEYS.incrementAndGet() + "Q";
        assertThat(send("/api/projects", Map.of("key", projectKey, "name", "依頼テスト", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult type = send(
                "/api/projects/" + projectKey + "/request-types",
                Map.of(
                        "name",
                        "PC のトラブル",
                        "description",
                        "",
                        "fields",
                        List.of(
                                Map.of("label", "アプリ", "kind", "SHORT_TEXT", "required", false, "options", List.of()),
                                Map.of(
                                        "label",
                                        "影響",
                                        "kind",
                                        "SELECT",
                                        "required",
                                        true,
                                        "options",
                                        List.of("自分だけ", "全社")))),
                admin);
        assertThat(type).hasStatus(HttpStatus.CREATED);
        typeId = read(type, "$.id");
        appFieldId = read(type, "$.fields[0].id");
        impactFieldId = read(type, "$.fields[1].id");
    }

    @Test
    void customerSubmitsRequestsNumberedPerProject() throws UnsupportedEncodingException {
        MvcTestResult first = submit(alice, Map.of(appFieldId, " Outlook ", impactFieldId, "全社"));

        assertThat(first).hasStatus(HttpStatus.CREATED).hasHeader("Location", "/api/requests/" + projectKey + "-1");
        assertThat(first).bodyJson().extractingPath("$.status").isEqualTo("WAITING_FOR_SUPPORT");
        assertThat(first).bodyJson().extractingPath("$.requestTypeName").isEqualTo("PC のトラブル");
        assertThat(first).bodyJson().extractingPath("$.requestTypeId").isEqualTo(typeId);
        assertThat(first)
                .bodyJson()
                .extractingPath("$.answers[*].label")
                .asArray()
                .containsExactly("アプリ", "影響");
        assertThat(first)
                .bodyJson()
                .extractingPath("$.answers[*].value")
                .asArray()
                .containsExactly("Outlook", "全社");

        assertThat(submit(bob, Map.of(impactFieldId, "自分だけ")))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .extractingPath("$.key")
                .isEqualTo(projectKey + "-2");
    }

    @Test
    void blankOptionalAnswersAreLeftOut() {
        assertThat(submit(alice, Map.of(appFieldId, "  ", impactFieldId, "全社")))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .extractingPath("$.answers[*].label")
                .asArray()
                .containsExactly("影響");
    }

    @Test
    void answersMustFitTheForm() {
        assertThat(submit(alice, Map.of())).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(submit(alice, Map.of(impactFieldId, "部署"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(submit(alice, Map.of(impactFieldId, "全社", typeId, "x"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send(
                        "/api/projects/" + projectKey + "/requests",
                        Map.of(
                                "requestTypeId",
                                typeId,
                                "summary",
                                " ",
                                "details",
                                "",
                                "answers",
                                Map.of(impactFieldId, "全社")),
                        alice))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void unknownRequestTypeIsNotFound() {
        assertThat(send(
                        "/api/projects/" + projectKey + "/requests",
                        Map.of(
                                "requestTypeId",
                                "00000000-0000-7000-8000-000000000000",
                                "summary",
                                "x",
                                "details",
                                "",
                                "answers",
                                Map.of()),
                        alice))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void customersSeeOnlyTheirOwnRequestsAndAgentsSeeAll() throws UnsupportedEncodingException {
        String key = read(submit(alice, Map.of(impactFieldId, "全社")), "$.key");

        assertThat(mvc.get().uri("/api/requests/" + key).with(alice)).hasStatusOk();
        assertThat(mvc.get().uri("/api/requests/" + key).with(bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/requests/" + key).with(agent)).hasStatusOk();
    }

    @Test
    void myRequestsAreNewestFirst() throws UnsupportedEncodingException {
        String older = read(submit(alice, Map.of(impactFieldId, "全社")), "$.key");
        String newer = read(submit(alice, Map.of(impactFieldId, "自分だけ")), "$.key");
        String bobs = read(submit(bob, Map.of(impactFieldId, "全社")), "$.key");

        MvcTestResult mine = mvc.get().uri("/api/requests/mine").with(alice).exchange();
        List<String> keys = JsonPath.read(mine.getResponse().getContentAsString(StandardCharsets.UTF_8), "$[*].key");

        assertThat(keys).containsSubsequence(newer, older).doesNotContain(bobs);
    }

    @Test
    void requestKeepsItsContentWhenTheRequestTypeIsDeleted() throws UnsupportedEncodingException {
        String key = read(submit(alice, Map.of(impactFieldId, "全社")), "$.key");

        assertThat(mvc.delete()
                        .uri("/api/projects/" + projectKey + "/request-types/" + typeId)
                        .with(admin)
                        .with(csrf()))
                .hasStatus(HttpStatus.NO_CONTENT);

        MvcTestResult request =
                mvc.get().uri("/api/requests/" + key).with(alice).exchange();
        assertThat(request)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.requestTypeName")
                .isEqualTo("PC のトラブル");
        assertThat(request).bodyJson().extractingPath("$.requestTypeId").isNull();
        assertThat(request).bodyJson().extractingPath("$.answers[0].value").isEqualTo("全社");
    }

    @Test
    void malformedRequestKeyIsRejected() {
        assertThat(mvc.get().uri("/api/requests/it-1").with(alice)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult submit(RequestPostProcessor as, Map<String, String> answers) {
        return send(
                "/api/projects/" + projectKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "PC が動かない", "details", "朝から起動しません", "answers", answers),
                as);
    }

    private RequestPostProcessor signedIn(String email, String role) {
        jdbc.sql("""
                        INSERT INTO users (email, display_name, password_hash, role)
                        VALUES (:email, :email, 'unused', :role)
                        ON CONFLICT (email) DO NOTHING
                        """).param("email", email).param("role", role).update();
        return user(users.loadUserByUsername(email));
    }

    private MvcTestResult send(String uri, Object body, RequestPostProcessor as) {
        return mvc.post()
                .uri(uri)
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
