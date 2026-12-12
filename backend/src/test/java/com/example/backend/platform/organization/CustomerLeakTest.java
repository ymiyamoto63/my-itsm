package com.example.backend.platform.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.platform.organization.EndpointSweep.Endpoint;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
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

class CustomerLeakTest extends ApiTest {

    private static final String MARK = "othercompanymark";
    private static final String SERVICE = "ORGLEAK";

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    private final Map<String, String> ids = new HashMap<>();
    private String typeId = "";
    private String service = "";

    @Test
    @Requirement(id = "I1")
    void nothingOfAnotherCustomerOrganizationCanBeReadOrChanged() {
        RequestPostProcessor admin = signedIn("leak.admin@example.com", "管理者", "ADMIN");
        RequestPostProcessor theirCustomer = signedIn("leak.customer@example.com", "取引先のお客様", "CUSTOMER");
        RequestPostProcessor customer = signedIn("leak.other@example.com", "別の会社のお客様", "CUSTOMER");
        String theirs = read(created(post("/api/organizations", Map.of("name", MARK + "商事"), admin)), "$.id");
        String ours = read(created(post("/api/organizations", Map.of("name", "別の会社"), admin)), "$.id");
        created(post("/api/organizations/" + theirs + "/members", Map.of("email", "leak.customer@example.com"), admin));
        created(post("/api/organizations/" + ours + "/members", Map.of("email", "leak.other@example.com"), admin));
        ids.put("organization", theirs);
        fillTheCompany(admin, theirCustomer);
        String before = fingerprint(admin);

        List<String> leaks = new ArrayList<>();
        for (Endpoint endpoint : EndpointSweep.endpoints(mappings, this::valueFor)) {
            MvcTestResult result = EndpointSweep.call(mvc, endpoint, customer);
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

    private void fillTheCompany(RequestPostProcessor admin, RequestPostProcessor customer) {
        created(post("/api/services", Map.of("key", SERVICE, "name", "取引先のサービス", "description", ""), admin));
        typeId = type("相談", "SERVICE_REQUEST", admin);
        String incidentType = type("障害", "INCIDENT", admin);
        ids.put("request", submit(typeId, customer));
        ok(put(
                "/api/requests/" + ids.get("request") + "/sharing",
                Map.of("sharedWith", ids.get("organization")),
                customer));
        String incident = submit(incidentType, admin);
        ok(put("/api/requests/" + ids.get("request") + "/labels", Map.of("labels", List.of(MARK)), admin));
        ok(put("/api/requests/" + incident + "/major-incident", Map.of(), admin));
        String assetType = read(
                created(post("/api/asset-types", Map.of("name", "取引先の PC", "attributes", List.of()), admin)), "$.id");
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
        service = createService("取引先のメール", "TIER_1", admin);
        ok(put("/api/service-catalog/" + service + "/assets", Map.of("assetIds", List.of(ids.get("asset"))), admin));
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
        fillTheContract(admin, customer, assetType);
    }

    private void fillTheContract(RequestPostProcessor admin, RequestPostProcessor customer, String assetType) {
        String organization = ids.get("organization");
        ids.put(
                "company",
                jdbc.sql("SELECT company_id::text FROM organizations WHERE id = :id::uuid")
                        .param("id", organization)
                        .query(String.class)
                        .single());
        ids.put(
                "contract",
                read(
                        created(post(
                                "/api/contracts",
                                Map.of(
                                        "serviceId",
                                        serviceIdOf(SERVICE),
                                        "organizationId",
                                        organization,
                                        "startsOn",
                                        "2000-01-01"),
                                admin)),
                        "$.id"));
        Map<String, @Nullable Object> announcement = new HashMap<>();
        announcement.put("itServiceKey", SERVICE);
        announcement.put("title", MARK);
        announcement.put("body", MARK);
        announcement.put("tone", "OUTAGE");
        announcement.put("startsAt", Instant.now().minus(Duration.ofHours(1)).toString());
        announcement.put("endsAt", null);
        announcement.put("customers", List.of(Map.of("kind", "ORGANIZATION", "id", organization)));
        ids.put("announcement", read(created(post("/api/announcements", announcement, admin)), "$.id"));
        Map<String, @Nullable Object> asset = new HashMap<>();
        asset.put("typeId", assetType);
        asset.put("name", MARK + "-003");
        asset.put("owner", null);
        asset.put("attributes", Map.of());
        asset.put("customer", Map.of("kind", "ORGANIZATION", "id", organization));
        ids.put("customer-asset", read(created(post("/api/assets", asset, admin)), "$.id"));
        String rated = submit(typeId, customer);
        ok(transition(rated, "RESOLVED", admin));
        ok(put("/api/requests/" + rated + "/satisfaction", Map.of("rating", 2, "comment", MARK), customer));
    }

    private String fingerprint(RequestPostProcessor admin) {
        return body(get("/api/requests/" + ids.get("request"), admin))
                + body(get("/api/requests/" + ids.get("request") + "/activity", admin))
                + body(get("/api/requests/" + ids.get("request") + "/tasks", admin))
                + body(get("/api/requests/" + ids.get("request") + "/assessment", admin))
                + body(get("/api/assets/" + ids.get("asset") + "/relations", admin))
                + body(get("/api/service-catalog/" + service + "/assets", admin))
                + body(get("/api/assets/" + ids.get("asset"), admin))
                + body(get("/api/organizations/" + ids.get("organization") + "/members", admin));
    }

    private String valueFor(String name, String before) {
        if (name.equals("key")) {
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
            case "services" -> service;
            case "attachments" -> ids.getOrDefault("attachment", "");
            case "tasks" -> ids.getOrDefault("task", "");
            case "relations" -> ids.getOrDefault("relation", "");
            case "organizations" -> ids.getOrDefault("organization", "");
            case "customer-companies" -> ids.getOrDefault("company", "");
            case "contracts" -> ids.getOrDefault("contract", "");
            case "announcements" -> ids.getOrDefault("announcement", "");
            default -> UUID.randomUUID().toString();
        };
    }

    private String type(String name, String category, RequestPostProcessor admin) {
        return read(
                created(post(
                        "/api/services/" + SERVICE + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", category, "fields", List.of()),
                        admin)),
                "$.id");
    }

    private String submit(String typeId, RequestPostProcessor as) {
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
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return result;
    }

    private static void ok(MvcTestResult result) {
        assertThat(result.getResponse().getStatus() / 100).as(body(result)).isEqualTo(2);
    }
}
