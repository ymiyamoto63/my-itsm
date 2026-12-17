package com.example.backend.platform.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.platform.organization.EndpointSweep.Endpoint;
import com.example.backend.platform.organization.ReferenceSweep.Outcome;
import com.example.backend.platform.organization.ReferenceSweep.Reference;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class CustomerLeakTest extends ApiTest {

    private static final String MARK = "othercompanymark";
    private static final String SERVICE = "ORGLEAK";
    private static final String THEIR_CUSTOMER = "leak.customer@example.com";
    private static final String NO_TEAM = UUID.randomUUID().toString();
    private static final String COLLEAGUE = "leak.other2@example.com";

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    private final Map<String, String> ids = new HashMap<>();
    private final Map<String, String> owned = new HashMap<>();
    private final Map<Reference, String> theirs = new EnumMap<>(Reference.class);
    private final Map<Reference, String> ours = new EnumMap<>(Reference.class);
    private String typeId = "";
    private String service = "";

    @Test
    @Requirement(id = "I1")
    void nothingOfAnotherCustomerOrganizationCanBeReadOrChanged() {
        RequestPostProcessor admin = signedIn("leak.admin@example.com", "管理者", "ADMIN");
        RequestPostProcessor theirCustomer = signedIn(THEIR_CUSTOMER, "取引先のお客様", "CUSTOMER");
        RequestPostProcessor customer = signedIn("leak.other@example.com", "別の会社のお客様", "CUSTOMER");
        String theirOrganization =
                read(created(post("/api/organizations", Map.of("name", MARK + "商事"), admin)), "$.id");
        String ourOrganization = read(created(post("/api/organizations", Map.of("name", "別の会社"), admin)), "$.id");
        created(post("/api/organizations/" + theirOrganization + "/members", Map.of("email", THEIR_CUSTOMER), admin));
        created(post(
                "/api/organizations/" + ourOrganization + "/members",
                Map.of("email", "leak.other@example.com"),
                admin));
        signedIn(COLLEAGUE, "別の会社の同僚", "CUSTOMER");
        created(post("/api/organizations/" + ourOrganization + "/members", Map.of("email", COLLEAGUE), admin));
        ids.put("organization", theirOrganization);
        owned.put("organization", ourOrganization);
        fillTheCompany(admin, theirCustomer);
        fillTheReferences(admin, customer);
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

        Outcome references = ReferenceSweep.exercise(
                mvc,
                ReferenceSweep.calls(mappings, this::ownValueFor, ours, theirs, json::writeValueAsString),
                customer,
                this::shows,
                body -> renewed(body, customer));
        leaks.addAll(references.leaks());
        for (Endpoint endpoint : EndpointSweep.endpoints(mappings, this::ownValueFor)) {
            if (endpoint.verb() == RequestMethod.GET) {
                MvcTestResult result = EndpointSweep.call(mvc, endpoint, customer);
                if (result.getUnresolvedException() == null && shows(result)) {
                    leaks.add(endpoint + " showed after the references " + body(result));
                }
            }
        }

        assertThat(leaks).isEmpty();
        assertThat(references.accepted()).isEqualTo(ACCEPTED.keySet());
        assertThat(references.unexercised()).isEqualTo(UNEXERCISED.keySet());
        assertThat(fingerprint(admin)).isEqualTo(before);
    }

    private static final Map<String, String> ACCEPTED = new TreeMap<>(
            Map.of("POST /api/password-reset", "answers the same whether or not the address belongs to anyone"));

    private static final Map<String, String> UNEXERCISED = new TreeMap<>(Map.ofEntries(
            Map.entry("POST /api/contracts", "a contract names a service, which the body generator leaves empty"),
            Map.entry(
                    "POST /api/legal-holds", "a hold names a company or a request, and the body generator names both"),
            Map.entry("POST /api/queue/bulk", "the change is one of several shapes the body generator does not pick"),
            Map.entry("POST /api/services", "the body generator fills the new service's key with a request key")));

    private String renewed(String body, RequestPostProcessor as) {
        String attachment = owned.getOrDefault("attachment", "");
        return body.contains(attachment) ? body.replace(attachment, attachment(as, "renewed")) : body;
    }

    private boolean shows(MvcTestResult result) {
        return result.getResponse().getStatus() != HttpStatus.NOT_FOUND.value()
                && body(result).contains(MARK);
    }

    private void fillTheReferences(RequestPostProcessor admin, RequestPostProcessor customer) {
        String ownOrganization = owned.getOrDefault("organization", "");
        owned.put(
                "company",
                jdbc.sql("SELECT company_id::text FROM organizations WHERE id = :id::uuid")
                        .param("id", ownOrganization)
                        .query(String.class)
                        .single());
        owned.put("request", submitOwn(customer));
        owned.put("other-request", submitOwn(customer));
        owned.put("attachment", attachment(customer, "ours"));
        String assetType = read(
                created(post("/api/asset-types", Map.of("name", "別の会社の PC", "attributes", List.of()), admin)), "$.id");
        Map<String, @Nullable Object> asset = new HashMap<>();
        asset.put("typeId", assetType);
        asset.put("name", "OURS-001");
        asset.put("owner", null);
        asset.put("attributes", Map.of());
        asset.put("customer", Map.of("kind", "ORGANIZATION", "id", ownOrganization));
        owned.put("asset", read(created(post("/api/assets", asset, admin)), "$.id"));
        asset.put("name", "OURS-002");
        owned.put("other-asset", read(created(post("/api/assets", asset, admin)), "$.id"));
        theirs.put(Reference.REQUEST, ids.getOrDefault("request", ""));
        theirs.put(Reference.REQUEST_TYPE, typeId);
        theirs.put(Reference.SERVICE, SERVICE);
        theirs.put(Reference.ORGANIZATION, ids.getOrDefault("organization", ""));
        theirs.put(Reference.COMPANY, ids.getOrDefault("company", ""));
        theirs.put(Reference.CUSTOMER, idOf(THEIR_CUSTOMER));
        theirs.put(Reference.CUSTOMER_EMAIL, THEIR_CUSTOMER);
        theirs.put(Reference.ATTACHMENT, ids.getOrDefault("attachment", ""));
        theirs.put(Reference.ASSET, ids.getOrDefault("customer-asset", ""));
        theirs.put(Reference.ASSET_TYPE, assetType);
        theirs.put(Reference.TEAM, NO_TEAM);
        ours.put(Reference.REQUEST, owned.getOrDefault("other-request", ""));
        ours.put(Reference.REQUEST_TYPE, typeId);
        ours.put(Reference.SERVICE, SERVICE);
        ours.put(Reference.ORGANIZATION, ownOrganization);
        ours.put(Reference.COMPANY, owned.getOrDefault("company", ""));
        ours.put(Reference.CUSTOMER, idOf(COLLEAGUE));
        ours.put(Reference.CUSTOMER_EMAIL, COLLEAGUE);
        ours.put(Reference.ATTACHMENT, owned.getOrDefault("attachment", ""));
        ours.put(Reference.ASSET, owned.getOrDefault("other-asset", ""));
        ours.put(Reference.ASSET_TYPE, assetType);
        ours.put(Reference.TEAM, NO_TEAM);
    }

    private String submitOwn(RequestPostProcessor customer) {
        return read(
                created(post(
                        "/api/services/" + SERVICE + "/requests",
                        Map.of(
                                "requestTypeId",
                                typeId,
                                "summary",
                                "別の会社の依頼",
                                "details",
                                "別の会社の依頼",
                                "answers",
                                Map.of()),
                        customer)),
                "$.key");
    }

    private String ownValueFor(String name, String before) {
        if (name.equals("key") || name.equals("itServiceKey") || name.equals("requestKey")) {
            return before.startsWith("/api/services/") ? SERVICE : owned.getOrDefault("request", "");
        }
        if (name.equals("typeId")) {
            return typeId;
        }
        if (name.equals("token") || name.equals("secret")) {
            return "not-a-secret";
        }
        return switch (EndpointSweep.ownerOf(before)) {
            case "request-types" -> typeId;
            case "assets" -> owned.getOrDefault("asset", "");
            case "attachments" -> owned.getOrDefault("attachment", "");
            case "organizations" -> owned.getOrDefault("organization", "");
            case "customer-companies" -> owned.getOrDefault("company", "");
            case "request-keys" -> owned.getOrDefault("request", "");
            default -> UUID.randomUUID().toString();
        };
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
        String incident = submit(incidentType, customer);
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
        ids.put("attachment", attachment(admin, MARK));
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

    private String attachment(RequestPostProcessor as, String name) {
        return read(
                created(mvc.post()
                        .uri("/api/attachments")
                        .multipart()
                        .file(new MockMultipartFile(
                                "file", name + ".txt", "text/plain", name.getBytes(StandardCharsets.UTF_8)))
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
