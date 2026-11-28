package com.example.backend.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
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

class ProjectApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;

    @BeforeEach
    void signIn() {
        admin = signedIn("project.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("project.agent@example.com", "担当者", "AGENT");
    }

    @Test
    void adminCreatesAndListsProjects() {
        String key = newKey();

        assertThat(post("/api/projects", project(key, "IT サポート"), admin))
                .hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "/api/projects/" + key);
        assertThat(mvc.get().uri("/api/projects").with(agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[?(@.key == '" + key + "')].name")
                .asArray()
                .containsExactly("IT サポート");
        assertThat(put("/api/projects/" + key, Map.of("name", "IT 窓口", "description", "改名"), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.name")
                .isEqualTo("IT 窓口");
        assertThat(mvc.get().uri("/api/projects/" + key).with(agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.description")
                .isEqualTo("改名");
    }

    @Test
    void onlyAdminsChangeProjects() {
        String key = newKey();

        assertThat(post("/api/projects", project(key, "x"), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/projects/" + key).with(admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void projectKeyMustBeUppercaseAndUnique() {
        String key = newKey();

        assertThat(post("/api/projects", project("it", "x"), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/projects", project(key, "x"), admin)).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/projects", project(key, "y"), admin)).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void missingFieldsAreRejected() {
        assertThat(post("/api/projects", Map.of("key", newKey()), admin)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void requestTypeFieldsCanBeAddedReorderedAndRemoved() {
        String key = createProject();
        String types = "/api/projects/" + key + "/request-types";

        MvcTestResult created = post(
                types,
                requestType(
                        "アカウント申請",
                        List.of(
                                field(null, "理由", "LONG_TEXT", List.of()),
                                field(null, "システム", "SELECT", List.of("メール", "Wiki")))),
                admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String id = read(created, "$.id");
        String reasonId = read(created, "$.fields[0].id");
        String systemId = read(created, "$.fields[1].id");
        assertThat(mvc.get().uri(types + "/" + id).with(agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.fields[*].label")
                .asArray()
                .containsExactly("理由", "システム");

        MvcTestResult updated = put(
                types + "/" + id,
                requestType(
                        "アカウント申請",
                        List.of(
                                field(systemId, "対象システム", "SELECT", List.of("メール")),
                                field(null, "期限", "SHORT_TEXT", List.of()))),
                admin);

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

        assertThat(mvc.delete().uri(types + "/" + id).with(admin).with(csrf())).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri(types + "/" + id).with(admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void requestTypesAreListedInCreationOrder() {
        String key = createProject();
        String types = "/api/projects/" + key + "/request-types";
        post(types, requestType("B の依頼", List.of()), admin);
        post(types, requestType("A の依頼", List.of()), admin);

        assertThat(mvc.get().uri(types).with(agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[*].name")
                .asArray()
                .containsExactly("B の依頼", "A の依頼");
    }

    @Test
    void selectFieldNeedsOptions() {
        String key = createProject();

        assertThat(post(
                        "/api/projects/" + key + "/request-types",
                        requestType("x", List.of(field(null, "種類", "SELECT", List.of()))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void duplicateRequestTypeNameConflicts() {
        String key = createProject();
        String types = "/api/projects/" + key + "/request-types";

        assertThat(post(types, requestType("同じ名前", List.of()), admin)).hasStatus(HttpStatus.CREATED);
        assertThat(post(types, requestType("同じ名前", List.of()), admin)).hasStatus(HttpStatus.CONFLICT);

        String other = read(post(types, requestType("別の名前", List.of()), admin), "$.id");
        assertThat(put(types + "/" + other, requestType("同じ名前", List.of()), admin))
                .hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void agentsCannotChangeRequestTypes() {
        String key = createProject();

        assertThat(post("/api/projects/" + key + "/request-types", requestType("x", List.of()), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    private String createProject() {
        String key = newKey();
        assertThat(post("/api/projects", project(key, "テスト"), admin)).hasStatus(HttpStatus.CREATED);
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
}
