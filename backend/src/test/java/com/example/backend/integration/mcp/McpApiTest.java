package com.example.backend.integration.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;

class McpApiTest extends ApiTest {

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String stamp = "";
    private String itServiceKey = "";
    private String requestKey = "";

    @BeforeEach
    void setUp() {
        stamp = UUID.randomUUID().toString().substring(0, 8);
        admin = signedIn("mcp.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("mcp.agent." + stamp + "@example.com", "担当者", "AGENT");
        alice = signedIn("mcp.alice." + stamp + "@example.com", "アリス", "CUSTOMER");
        itServiceKey = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "相談", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String type = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        requestKey = read(
                post(
                        "/api/services/" + itServiceKey + "/requests",
                        Map.of(
                                "requestTypeId",
                                type,
                                "summary",
                                "VPN が切れる " + stamp,
                                "details",
                                "社外から使えない",
                                "answers",
                                Map.of(),
                                "attachmentIds",
                                List.of()),
                        alice),
                "$.key");
        comment("証明書を入れ直してください", false);
        comment("社内だけのメモ " + stamp, true);
    }

    @Test
    @Requirement(id = "R69-0-254", value = "MCP サーバーのツールのうち、依頼の作成と依頼への返信だけを変更を伴うツールとして示す")
    void marksWhichToolsChangeSomething() {
        JsonNode tools =
                call(tokenOf(alice), "tools/list", Map.of()).path("result").path("tools");

        Map<String, Boolean> readOnly = new TreeMap<>();
        tools.forEach(tool -> readOnly.put(
                tool.path("name").asString(),
                tool.path("annotations").path("readOnlyHint").asBoolean()));
        assertThat(readOnly)
                .isEqualTo(Map.of(
                        "search_articles", true,
                        "get_request", true,
                        "list_my_requests", true,
                        "list_request_forms", true,
                        "create_request", false,
                        "reply_to_request", false));
    }

    @Test
    @Requirement(id = "R69-0-255", value = "MCP サーバーでは API トークンの持ち主として依頼フォームを見て依頼を作り、自分の依頼に返信できるが、関わりの無い依頼には返信できない")
    void raisesAndAnswersARequestAsTheTokensOwner() {
        String customer = tokenOf(alice);
        JsonNode forms = structuredOf(tool(customer, "list_request_forms", Map.of("service", itServiceKey)));
        JsonNode form = forms.path("services").path(0).path("forms").path(0);
        assertThat(form.path("name").asString()).isEqualTo("相談");

        JsonNode created = tool(
                customer,
                "create_request",
                Map.of(
                        "service",
                        itServiceKey,
                        "form",
                        form.path("id").asString(),
                        "summary",
                        "プリンターが使えない " + stamp,
                        "details",
                        "3 階の複合機"));
        assertThat(created.path("isError").asBoolean()).isFalse();
        String key = structuredOf(created).path("key").asString();
        assertThat(textOf(tool(customer, "list_my_requests", Map.of()))).contains(key);

        JsonNode replied = tool(customer, "reply_to_request", Map.of("key", key, "body", "急ぎです " + stamp));
        assertThat(replied.path("isError").asBoolean()).isFalse();
        assertThat(structuredOf(replied).path("path").asString()).isEqualTo("/requests/" + key);
        assertThat(textOf(tool(tokenOf(agent), "get_request", Map.of("key", key))))
                .contains("プリンターが使えない " + stamp)
                .contains("3 階の複合機")
                .contains("急ぎです " + stamp);

        RequestPostProcessor bob = signedIn("mcp.bob." + stamp + "@example.com", "ボブ", "CUSTOMER");
        JsonNode stranger = tool(tokenOf(bob), "reply_to_request", Map.of("key", key, "body", "横から"));
        assertThat(stranger.path("isError").asBoolean()).isTrue();
        assertThat(textOf(tool(tokenOf(agent), "get_request", Map.of("key", key))))
                .doesNotContain("横から");
    }

    @Test
    @Requirement(id = "R69-0-255")
    void answersTheFieldsOfAForm() {
        assertThat(post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of(
                                "name",
                                "PC の貸し出し",
                                "description",
                                "",
                                "workCategory",
                                "SERVICE_REQUEST",
                                "fields",
                                List.of(Map.of(
                                        "label",
                                        "内線番号",
                                        "kind",
                                        "SHORT_TEXT",
                                        "required",
                                        true,
                                        "options",
                                        List.of()))),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        String customer = tokenOf(alice);
        JsonNode forms = structuredOf(tool(customer, "list_request_forms", Map.of("service", itServiceKey)))
                .path("services")
                .path(0)
                .path("forms");
        JsonNode form = StreamSupport.stream(forms.spliterator(), false)
                .filter(candidate -> candidate.path("name").asString().equals("PC の貸し出し"))
                .findFirst()
                .orElseThrow();
        JsonNode field = form.path("fields").path(0);
        assertThat(field.path("label").asString()).isEqualTo("内線番号");
        assertThat(field.path("kind").asString()).isEqualTo("SHORT_TEXT");
        assertThat(field.path("required").asBoolean()).isTrue();

        Map<String, Object> request =
                Map.of("service", itServiceKey, "form", form.path("id").asString(), "summary", "PC を借りたい " + stamp);
        assertThat(tool(customer, "create_request", request).path("isError").asBoolean())
                .isTrue();
        Map<String, Object> answered = new TreeMap<>(request);
        answered.put("fields", Map.of(field.path("id").asString(), "1234"));
        JsonNode created = tool(customer, "create_request", answered);
        assertThat(created.path("isError").asBoolean()).isFalse();

        String key = structuredOf(created).path("key").asString();
        assertThat(readAll(get("/api/requests/" + key, alice), "$.answers[*].value"))
                .containsExactly("1234");
    }

    @Test
    @Requirement(id = "R69-0-256", value = "MCP サーバーで依頼フォームが見え、依頼を作れるのは、トークンの持ち主が使えるサービスだけ")
    void raisesRequestsOnlyOnServicesTheOwnerMayUse() {
        String form = structuredOf(tool(tokenOf(alice), "list_request_forms", Map.of("service", itServiceKey)))
                .path("services")
                .path(0)
                .path("forms")
                .path(0)
                .path("id")
                .asString();
        requireContracts(itServiceKey);

        JsonNode refused = tool(
                tokenOf(alice),
                "create_request",
                Map.of("service", itServiceKey, "form", form, "summary", "使えないサービス " + stamp));

        assertThat(refused.path("isError").asBoolean()).isTrue();
        assertThat(textOf(tool(tokenOf(alice), "list_request_forms", Map.of()))).doesNotContain(itServiceKey);
        assertThat(jdbc.sql("SELECT count(*) FROM service_requests WHERE summary = :summary")
                        .param("summary", "使えないサービス " + stamp)
                        .query(Integer.class)
                        .single())
                .isZero();
    }

    @Test
    @Requirement(id = "R69-0-257", value = "MCP サーバーはトークンの持ち主に見える依頼・コメント・記事だけを返し、お客様には社内メモを見せない")
    void readsARequestAsTheTokensOwner() {
        String customer = tokenOf(alice);
        String staff = tokenOf(agent);

        JsonNode asCustomer = tool(customer, "get_request", Map.of("key", requestKey));
        assertThat(asCustomer.path("isError").asBoolean()).isFalse();
        assertThat(textOf(asCustomer))
                .contains("VPN が切れる " + stamp)
                .contains("証明書を入れ直してください")
                .contains("担当者")
                .doesNotContain("社内だけのメモ");
        assertThat(textOf(tool(staff, "get_request", Map.of("key", requestKey))))
                .contains("社内だけのメモ " + stamp);
        assertThat(textOf(tool(customer, "list_my_requests", Map.of()))).contains(requestKey);

        RequestPostProcessor bob = signedIn("mcp.bob." + stamp + "@example.com", "ボブ", "CUSTOMER");
        JsonNode asStranger = tool(tokenOf(bob), "get_request", Map.of("key", requestKey));
        assertThat(asStranger.path("isError").asBoolean()).isTrue();
        assertThat(textOf(asStranger)).doesNotContain("VPN が切れる");
        assertThat(textOf(tool(tokenOf(bob), "list_my_requests", Map.of()))).doesNotContain(requestKey);
    }

    @Test
    @Requirement(id = "R69-0-257")
    void hidesTheRequestsOfServicesTheAgentDoesNotHandle() {
        String department = jdbc.sql("INSERT INTO departments (name) VALUES (:name) RETURNING id")
                .param("name", "MCP の主管部 " + stamp)
                .query(UUID.class)
                .single()
                .toString();
        jdbc.sql("UPDATE services SET department_id = CAST(:department AS uuid) WHERE key = :key")
                .param("department", department)
                .param("key", itServiceKey)
                .update();
        assertThat(get("/api/requests/" + requestKey, agent)).hasStatus(HttpStatus.NOT_FOUND);

        JsonNode outside = tool(tokenOf(agent), "get_request", Map.of("key", requestKey));
        assertThat(outside.path("isError").asBoolean()).isTrue();
        assertThat(textOf(outside)).doesNotContain("VPN が切れる");
        assertThat(textOf(tool(tokenOf(admin), "get_request", Map.of("key", requestKey))))
                .contains("VPN が切れる " + stamp);
    }

    @Test
    @Requirement(id = "R69-0-257")
    void findsOnlyTheArticlesTheOwnerMayRead() {
        article("一般公開の VPN の手順", "PUBLIC");
        article("担当者だけの VPN の手順", "STAFF");

        assertThat(textOf(tool(tokenOf(alice), "search_articles", Map.of("query", stamp))))
                .contains("一般公開の VPN の手順")
                .doesNotContain("担当者だけ");
        assertThat(textOf(tool(tokenOf(agent), "search_articles", Map.of("query", stamp))))
                .contains("一般公開の VPN の手順")
                .contains("担当者だけの VPN の手順");
    }

    @Test
    @Requirement(id = "R69-0-258", value = "トークンが無いか知らないトークンでの MCP サーバーの呼び出しは断る")
    void refusesCallsWithoutAToken() {
        assertThat(mvc.post()
                        .uri("/api/mcp")
                        .header(HttpHeaders.ACCEPT, "application/json, text/event-stream")
                        .contentType("application/json")
                        .content(body("tools/list", Map.of())))
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.post()
                        .uri("/api/mcp")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer mitsm_unknown")
                        .header(HttpHeaders.ACCEPT, "application/json, text/event-stream")
                        .contentType("application/json")
                        .content(body("tools/list", Map.of())))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private JsonNode tool(String token, String name, Map<String, Object> arguments) {
        return call(token, "tools/call", Map.of("name", name, "arguments", arguments))
                .path("result");
    }

    private JsonNode call(String token, String method, Map<String, Object> params) {
        MvcTestResult result = mvc.post()
                .uri("/api/mcp")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header(HttpHeaders.ACCEPT, "application/json, text/event-stream")
                .contentType("application/json")
                .content(body(method, params))
                .exchange();
        assertThat(result).hasStatusOk();
        return json.readTree(result.getResponse().getContentAsByteArray());
    }

    private String body(String method, Map<String, Object> params) {
        return json.writeValueAsString(Map.of("jsonrpc", "2.0", "id", 1, "method", method, "params", params));
    }

    private JsonNode structuredOf(JsonNode result) {
        return json.readTree(textOf(result));
    }

    private static String textOf(JsonNode result) {
        StringBuilder text = new StringBuilder();
        result.path("content")
                .forEach(content -> text.append(content.path("text").asString()));
        return text.toString();
    }

    private String tokenOf(RequestPostProcessor owner) {
        return read(post("/api/account/tokens", Map.of("name", "MCP"), owner), "$.secret");
    }

    private void comment(String body, boolean internal) {
        assertThat(post(
                        "/api/requests/" + requestKey + "/comments",
                        Map.of("body", body, "internal", internal, "attachmentIds", List.of()),
                        agent))
                .hasStatus(HttpStatus.CREATED);
    }

    private void article(String title, String audience) {
        assertThat(post(
                        "/api/services/" + itServiceKey + "/articles",
                        Map.of(
                                "title",
                                stamp + " " + title,
                                "body",
                                "本文 " + StandardCharsets.UTF_8.name(),
                                "published",
                                true,
                                "audience",
                                audience,
                                "customers",
                                List.of()),
                        agent))
                .hasStatus(HttpStatus.CREATED);
    }
}
