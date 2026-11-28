package com.example.backend.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.example.backend.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.json.JsonMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ProjectApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();
    private static final RequestPostProcessor ADMIN = user("admin").roles("ADMIN");
    private static final RequestPostProcessor AGENT = user("agent").roles("AGENT");

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    @Test
    void adminCreatesAndListsProjects() {
        String key = newKey();

        assertThat(send("POST", "/api/projects", project(key, "IT サポート"), ADMIN))
                .hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "/api/projects/" + key);
        assertThat(mvc.get().uri("/api/projects").with(AGENT))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[?(@.key == '" + key + "')].name")
                .asArray()
                .containsExactly("IT サポート");
        assertThat(send("PUT", "/api/projects/" + key, Map.of("name", "IT 窓口", "description", "改名"), ADMIN))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.name")
                .isEqualTo("IT 窓口");
        assertThat(mvc.get().uri("/api/projects/" + key).with(AGENT))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.description")
                .isEqualTo("改名");
    }

    @Test
    void onlyAdminsChangeProjects() {
        String key = newKey();

        assertThat(send("POST", "/api/projects", project(key, "x"), AGENT)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/projects/" + key).with(ADMIN)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void projectKeyMustBeUppercaseAndUnique() {
        String key = newKey();

        assertThat(send("POST", "/api/projects", project("it", "x"), ADMIN)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send("POST", "/api/projects", project(key, "x"), ADMIN)).hasStatus(HttpStatus.CREATED);
        assertThat(send("POST", "/api/projects", project(key, "y"), ADMIN)).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void missingFieldsAreRejected() {
        assertThat(send("POST", "/api/projects", Map.of("key", newKey()), ADMIN))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void requestTypeFieldsCanBeAddedReorderedAndRemoved() throws UnsupportedEncodingException {
        String key = createProject();
        String types = "/api/projects/" + key + "/request-types";

        MvcTestResult created = send(
                "POST",
                types,
                requestType(
                        "アカウント申請",
                        List.of(
                                field(null, "理由", "LONG_TEXT", List.of()),
                                field(null, "システム", "SELECT", List.of("メール", "Wiki")))),
                ADMIN);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String id = read(created, "$.id");
        String reasonId = read(created, "$.fields[0].id");
        String systemId = read(created, "$.fields[1].id");
        assertThat(mvc.get().uri(types + "/" + id).with(AGENT))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.fields[*].label")
                .asArray()
                .containsExactly("理由", "システム");

        MvcTestResult updated = send(
                "PUT",
                types + "/" + id,
                requestType(
                        "アカウント申請",
                        List.of(
                                field(systemId, "対象システム", "SELECT", List.of("メール")),
                                field(null, "期限", "SHORT_TEXT", List.of()))),
                ADMIN);

        assertThat(updated).hasStatusOk();
        assertThat(updated)
                .bodyJson()
                .extractingPath("$.fields[*].label")
                .asArray()
                .containsExactly("対象システム", "期限");
        assertThat(updated).bodyJson().extractingPath("$.fields[0].id").isEqualTo(systemId);
        assertThat(updated)
                .bodyJson()
                .extractingPath("$.fields[*].id")
                .asArray()
                .doesNotContain(reasonId);

        assertThat(mvc.delete().uri(types + "/" + id).with(ADMIN).with(csrf())).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri(types + "/" + id).with(ADMIN)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void requestTypesAreListedInCreationOrder() {
        String key = createProject();
        String types = "/api/projects/" + key + "/request-types";
        send("POST", types, requestType("B の依頼", List.of()), ADMIN);
        send("POST", types, requestType("A の依頼", List.of()), ADMIN);

        assertThat(mvc.get().uri(types).with(AGENT))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[*].name")
                .asArray()
                .containsExactly("B の依頼", "A の依頼");
    }

    @Test
    void selectFieldNeedsOptions() {
        String key = createProject();

        assertThat(send(
                        "POST",
                        "/api/projects/" + key + "/request-types",
                        requestType("x", List.of(field(null, "種類", "SELECT", List.of()))),
                        ADMIN))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void duplicateRequestTypeNameConflicts() {
        String key = createProject();
        String types = "/api/projects/" + key + "/request-types";

        assertThat(send("POST", types, requestType("同じ名前", List.of()), ADMIN)).hasStatus(HttpStatus.CREATED);
        assertThat(send("POST", types, requestType("同じ名前", List.of()), ADMIN)).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void agentsCannotChangeRequestTypes() {
        String key = createProject();

        assertThat(send("POST", "/api/projects/" + key + "/request-types", requestType("x", List.of()), AGENT))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    private String createProject() {
        String key = newKey();
        assertThat(send("POST", "/api/projects", project(key, "テスト"), ADMIN)).hasStatus(HttpStatus.CREATED);
        return key;
    }

    private static String newKey() {
        return "T" + KEYS.incrementAndGet() + "X";
    }

    private static Map<String, Object> project(String key, String name) {
        return Map.of("key", key, "name", name, "description", "");
    }

    private static Map<String, Object> requestType(String name, List<Map<String, Object>> fields) {
        return Map.of("name", name, "description", "", "fields", fields);
    }

    private static Map<String, Object> field(@Nullable String id, String label, String kind, List<String> options) {
        Map<String, Object> field =
                new HashMap<>(Map.of("label", label, "kind", kind, "required", true, "options", options));
        if (id != null) {
            field.put("id", id);
        }
        return field;
    }

    private MvcTestResult send(String method, String uri, Object body, RequestPostProcessor as) {
        var request = switch (method) {
            case "POST" -> mvc.post();
            case "PUT" -> mvc.put();
            default -> throw new IllegalArgumentException(method);
        };
        return request.uri(uri)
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
