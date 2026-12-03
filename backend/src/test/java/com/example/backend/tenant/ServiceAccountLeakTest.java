package com.example.backend.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.tenant.EndpointSweep.Endpoint;
import java.nio.charset.StandardCharsets;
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

class ServiceAccountLeakTest extends ApiTest {

    private static final String MARK = "branchmark";
    private static final String PROJECT = "BRLEAK";

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    private final Map<String, String> ids = new HashMap<>();
    private String typeId = "";
    private String service = "";

    @Test
    void nothingOfAnotherServiceAccountCanBeReadOrChanged() {
        RequestPostProcessor admin = signedIn("branch.admin@example.com", "管理者", "ADMIN");
        signedIn("branch.customer@example.com", "支店のお客様", "CUSTOMER");
        String branch = branch(admin);
        RequestPostProcessor theirAdmin = within(branch, admin);
        RequestPostProcessor theirCustomer = signedIn("branch.customer@example.com", "支店のお客様", "CUSTOMER");
        fillTheBranch(theirAdmin, theirCustomer);
        String before = fingerprint(admin);

        RequestPostProcessor agent = signedIn("branch.agent@example.com", "担当者", "AGENT");
        RequestPostProcessor customer = signedIn("branch.other@example.com", "本社のお客様", "CUSTOMER");

        List<String> leaks = new ArrayList<>();
        for (Endpoint endpoint : EndpointSweep.endpoints(mappings, this::valueFor)) {
            for (RequestPostProcessor as : List.of(agent, customer)) {
                MvcTestResult result = EndpointSweep.call(mvc, endpoint, as);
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
        }

        assertThat(leaks).isEmpty();
        assertThat(fingerprint(admin)).isEqualTo(before);
    }

    private String branch(RequestPostProcessor admin) {
        String site = read(created(post("/api/sites", Map.of("name", "支店"), admin)), "$.id");
        Map<String, @Nullable Object> account = new HashMap<>();
        account.put("name", "支店");
        account.put("siteId", site);
        account.put("departmentId", null);
        String branch = read(created(post("/api/service-accounts", account, admin)), "$.id");
        created(post(
                "/api/service-accounts/" + branch + "/members", Map.of("email", "branch.customer@example.com"), admin));
        assertThat(delete(
                        "/api/service-accounts/" + defaultServiceAccount().value() + "/members/"
                                + idOf("branch.customer@example.com"),
                        admin))
                .hasStatus(HttpStatus.NO_CONTENT);
        return branch;
    }

    private static RequestPostProcessor within(String serviceAccount, RequestPostProcessor as) {
        return request -> {
            request.addHeader("X-Service-Account", serviceAccount);
            return as.postProcessRequest(request);
        };
    }

    private void fillTheBranch(RequestPostProcessor admin, RequestPostProcessor customer) {
        created(post("/api/projects", Map.of("key", PROJECT, "name", "支店の窓口", "description", ""), admin));
        typeId = type("相談", "SERVICE_REQUEST", admin);
        String incidentType = type("障害", "INCIDENT", admin);
        ids.put("request", submit(typeId, customer));
        String incident = submit(incidentType, admin);
        ok(put("/api/requests/" + ids.get("request") + "/labels", Map.of("labels", List.of(MARK)), admin));
        ok(put("/api/requests/" + incident + "/major-incident", Map.of(), admin));
        ids.put("organization", read(created(post("/api/organizations", Map.of("name", MARK + "商事"), admin)), "$.id"));
        String assetType = read(
                created(post("/api/asset-types", Map.of("name", "支店の PC", "attributes", List.of()), admin)), "$.id");
        Map<String, @Nullable Object> asset = new HashMap<>();
        asset.put("typeId", assetType);
        asset.put("name", MARK + "-001");
        asset.put("owner", null);
        asset.put("attributes", Map.of());
        ids.put("asset", read(created(post("/api/assets", asset, admin)), "$.id"));
        asset.put("name", MARK + "-002");
        String dependency = read(created(post("/api/assets", asset, admin)), "$.id");
        ids.put(
                "relation",
                read(
                        created(post(
                                "/api/assets/" + ids.get("asset") + "/relations",
                                Map.of("targetId", dependency, "kind", "DEPENDS_ON"),
                                admin)),
                        "$.id"));
        service = read(
                created(post("/api/services", Map.of("name", "支店のメール", "description", "", "tier", "TIER_1"), admin)),
                "$.id");
        ok(put("/api/services/" + service + "/assets", Map.of("assetIds", List.of(ids.get("asset"))), admin));
        ok(put("/api/requests/" + incident + "/assets", Map.of("assetIds", List.of(ids.get("asset"))), admin));
        ids.put(
                "task",
                read(
                        created(post("/api/requests/" + ids.get("request") + "/tasks", Map.of("title", MARK), admin)),
                        "$.id"));
        ok(put(
                "/api/requests/" + ids.get("request") + "/assessment",
                Map.of("impact", "HIGH", "urgency", "LOW"),
                admin));
        ids.put("attachment", attachment(admin));
        ok(post(
                "/api/requests/" + ids.get("request") + "/comments",
                Map.of("body", MARK, "internal", false, "attachmentIds", List.of(ids.get("attachment"))),
                admin));
    }

    private String fingerprint(RequestPostProcessor admin) {
        return body(get("/api/requests/" + ids.get("request"), admin))
                + body(get("/api/requests/" + ids.get("request") + "/activity", admin))
                + body(get("/api/requests/" + ids.get("request") + "/tasks", admin))
                + body(get("/api/requests/" + ids.get("request") + "/assessment", admin))
                + body(get("/api/assets/" + ids.get("asset") + "/relations", admin))
                + body(get("/api/services/" + service + "/assets", admin))
                + body(get("/api/assets/" + ids.get("asset"), admin))
                + body(get("/api/organizations/" + ids.get("organization") + "/members", admin));
    }

    private String valueFor(String name, String before) {
        if (name.equals("key")) {
            return before.startsWith("/api/projects/") ? PROJECT : ids.getOrDefault("request", PROJECT + "-1");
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
            case "services" -> service;
            case "attachments" -> ids.getOrDefault("attachment", "");
            case "tasks" -> ids.getOrDefault("task", "");
            case "relations" -> ids.getOrDefault("relation", "");
            case "organizations" -> ids.getOrDefault("organization", "");
            default -> UUID.randomUUID().toString();
        };
    }

    private String type(String name, String category, RequestPostProcessor admin) {
        return read(
                created(post(
                        "/api/projects/" + PROJECT + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", category, "fields", List.of()),
                        admin)),
                "$.id");
    }

    private String submit(String typeId, RequestPostProcessor as) {
        return read(
                created(post(
                        "/api/projects/" + PROJECT + "/requests",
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
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return result;
    }

    private static void ok(MvcTestResult result) {
        assertThat(result.getResponse().getStatus() / 100).as(body(result)).isEqualTo(2);
    }
}
