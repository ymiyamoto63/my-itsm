package com.example.backend.platform.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.platform.organization.EndpointSweep.Endpoint;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class AgentLeakTest extends ApiTest {

    private static final String MARK = "otherservicemark";
    private static final String SERVICE = "AGLEAKA";
    private static final String OTHER_SERVICE = "AGLEAKB";
    private static final String CUSTOMER = "agentleak.customer@example.com";

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    private final Map<String, String> ids = new HashMap<>();
    private String typeId = "";

    @Test
    @Requirement(id = "I5", value = "スタッフは、担当しないサービスのものを読むことも変えることもできない")
    void nothingOfAServiceTheAgentDoesNotHandleCanBeReadOrChanged() {
        RequestPostProcessor admin = signedIn("agentleak.admin@example.com", "管理者", "ADMIN");
        RequestPostProcessor theirAgent = signedIn("agentleak.a@example.com", "A の担当者", "AGENT");
        RequestPostProcessor agent = signedIn("agentleak.b@example.com", "B の担当者", "AGENT");
        RequestPostProcessor customer = signedIn(CUSTOMER, MARK + "のお客様", "CUSTOMER");
        fillTheService(admin, theirAgent, customer);
        String before = fingerprint(admin);

        List<String> leaks = new ArrayList<>();
        for (Endpoint endpoint : EndpointSweep.endpoints(mappings, this::valueFor)) {
            MvcTestResult result = EndpointSweep.call(mvc, endpoint, agent);
            if (result.getUnresolvedException() != null) {
                continue;
            }
            String body = body(result);
            boolean notFound = result.getResponse().getStatus() == HttpStatus.NOT_FOUND.value();
            if (!notFound && (body.contains(MARK) || ids.values().stream().anyMatch(body::contains))) {
                leaks.add(endpoint + " showed " + body);
            }
            if (ids.values().stream().anyMatch(endpoint.path()::contains)
                    && result.getResponse().getStatus() / 100 == 2) {
                leaks.add(endpoint + " answered " + result.getResponse().getStatus());
            }
        }

        assertThat(leaks).isEmpty();
        assertThat(fingerprint(admin)).isEqualTo(before);
    }

    private void fillTheService(
            RequestPostProcessor admin, RequestPostProcessor theirAgent, RequestPostProcessor customer) {
        created(post("/api/services", Map.of("key", SERVICE, "name", "A のサービス", "description", ""), admin));
        created(post("/api/services", Map.of("key", OTHER_SERVICE, "name", "B のサービス", "description", ""), admin));
        typeId = type(SERVICE, "相談", admin);
        type(OTHER_SERVICE, "相談", admin);
        String organization = read(created(post("/api/organizations", Map.of("name", MARK + "商事"), admin)), "$.id");
        created(post("/api/organizations/" + organization + "/members", Map.of("email", CUSTOMER), admin));
        ids.put("organization", organization);
        ids.put(
                "company",
                jdbc.sql("SELECT company_id::text FROM organizations WHERE id = :id::uuid")
                        .param("id", organization)
                        .query(String.class)
                        .single());
        openPortalOnlyTo(SERVICE, List.of(), List.of(organization), admin);
        handOnlyTo(SERVICE, List.of("agentleak.a@example.com"), admin);
        openPortalOnlyTo(OTHER_SERVICE, List.of(), List.of(), admin);
        handOnlyTo(OTHER_SERVICE, List.of("agentleak.b@example.com"), admin);
        jdbc.sql("""
                        DELETE FROM department_members m USING users u, departments d
                        WHERE u.id = m.user_id AND d.id = m.department_id
                          AND u.email = 'agentleak.b@example.com' AND d.administers_system
                        """).update();

        ids.put("request", submit(customer));
        String request = ids.getOrDefault("request", "");
        ok(put("/api/requests/" + request + "/labels", Map.of("labels", List.of(MARK)), theirAgent));
        ids.put(
                "task",
                read(created(post("/api/requests/" + request + "/tasks", Map.of("title", MARK), theirAgent)), "$.id"));
        ids.put("attachment", attachment(theirAgent));
        ok(post(
                "/api/requests/" + request + "/comments",
                Map.of("body", MARK, "internal", true, "attachmentIds", List.of(ids.get("attachment"))),
                theirAgent));
        ids.put(
                "work-log",
                read(
                        created(post(
                                "/api/requests/" + request + "/work-logs",
                                Map.of(
                                        "minutes",
                                        30,
                                        "workedOn",
                                        LocalDate.now(ZoneId.of("Asia/Tokyo")).toString(),
                                        "note",
                                        MARK),
                                theirAgent)),
                        "$.id"));
        String assetType = read(
                created(post("/api/asset-types", Map.of("name", "A のお客様の PC", "attributes", List.of()), admin)),
                "$.id");
        Map<String, @Nullable Object> asset = new HashMap<>();
        asset.put("typeId", assetType);
        asset.put("name", MARK + "-001");
        asset.put("owner", null);
        asset.put("attributes", Map.of());
        asset.put("customer", Map.of("kind", "ORGANIZATION", "id", organization));
        ids.put("asset", read(created(post("/api/assets", asset, theirAgent)), "$.id"));
        ok(put("/api/requests/" + request + "/assets", Map.of("assetIds", List.of(ids.get("asset"))), theirAgent));
    }

    private String fingerprint(RequestPostProcessor admin) {
        String request = ids.getOrDefault("request", "");
        return body(get("/api/requests/" + request, admin))
                + body(get("/api/requests/" + request + "/activity", admin))
                + body(get("/api/requests/" + request + "/tasks", admin))
                + body(get("/api/requests/" + request + "/work-logs", admin))
                + body(get("/api/requests/" + request + "/assets", admin))
                + body(get("/api/assets/" + ids.get("asset"), admin))
                + body(get("/api/organizations/" + ids.get("organization") + "/members", admin));
    }

    private String valueFor(String name, String before) {
        if (name.equals("key") || name.equals("itServiceKey") || name.equals("requestKey")) {
            return before.startsWith("/api/services/") ? SERVICE : ids.getOrDefault("request", SERVICE + "-1");
        }
        if (name.equals("typeId")) {
            return typeId;
        }
        if (name.equals("token") || name.equals("secret")) {
            return "not-a-secret";
        }
        return switch (EndpointSweep.ownerOf(before)) {
            case "request-types" -> typeId;
            case "assets" -> ids.getOrDefault("asset", "");
            case "attachments" -> ids.getOrDefault("attachment", "");
            case "tasks" -> ids.getOrDefault("task", "");
            case "work-logs" -> ids.getOrDefault("work-log", "");
            case "organizations" -> ids.getOrDefault("organization", "");
            case "customer-companies" -> ids.getOrDefault("company", "");
            case "request-keys" -> ids.getOrDefault("request", "");
            default -> UUID.randomUUID().toString();
        };
    }

    private String type(String service, String name, RequestPostProcessor admin) {
        return read(
                created(post(
                        "/api/services/" + service + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin)),
                "$.id");
    }

    private String submit(RequestPostProcessor as) {
        return read(
                created(post(
                        "/api/services/" + SERVICE + "/requests",
                        Map.of("requestTypeId", typeId, "summary", MARK, "details", MARK, "answers", Map.of()),
                        as)),
                "$.key");
    }

    private String attachment(RequestPostProcessor as) {
        return read(
                created(mvc.post()
                        .uri("/api/attachments")
                        .multipart()
                        .file(new MockMultipartFile(
                                "file", MARK + ".txt", "text/plain", MARK.getBytes(StandardCharsets.UTF_8)))
                        .with(as)
                        .with(csrf())
                        .exchange()),
                "$.id");
    }

    private static MvcTestResult created(MvcTestResult result) {
        assertThat(result).as(body(result)).hasStatus(HttpStatus.CREATED);
        return result;
    }

    private static void ok(MvcTestResult result) {
        assertThat(result.getResponse().getStatus() / 100).as(body(result)).isEqualTo(2);
    }
}
