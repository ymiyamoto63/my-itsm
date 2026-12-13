package com.example.backend.platform.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.platform.organization.EndpointSweep.Endpoint;
import com.example.backend.platform.organization.ReferenceSweep.Outcome;
import com.example.backend.platform.organization.ReferenceSweep.Reference;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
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

class AgentLeakTest extends ApiTest {

    private static final String MARK = "otherservicemark";
    private static final String SERVICE = "AGLEAKA";
    private static final String OTHER_SERVICE = "AGLEAKB";
    private static final String CUSTOMER = "agentleak.customer@example.com";
    private static final String OWN_CUSTOMER = "agentleak.ours@example.com";
    private static final String OWN_PARTICIPANT = "agentleak.ours2@example.com";

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    private final Map<String, String> ids = new HashMap<>();
    private final Map<Reference, String> theirs = new EnumMap<>(Reference.class);
    private final Map<Reference, String> ours = new EnumMap<>(Reference.class);
    private final Map<String, String> owned = new HashMap<>();
    private String typeId = "";

    @Test
    @Requirement(id = "I5", value = "スタッフは、担当しないサービスのものを読むことも変えることもできない")
    void nothingOfAServiceTheAgentDoesNotHandleCanBeReadOrChanged() {
        RequestPostProcessor admin = signedIn("agentleak.admin@example.com", "管理者", "ADMIN");
        RequestPostProcessor theirAgent = signedIn("agentleak.a@example.com", "A の担当者", "AGENT");
        RequestPostProcessor agent = signedIn("agentleak.b@example.com", "B の担当者", "AGENT");
        RequestPostProcessor customer = signedIn(CUSTOMER, MARK + "のお客様", "CUSTOMER");
        fillTheService(admin, theirAgent, customer);
        fillTheReferences(admin, agent);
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

        Outcome references = ReferenceSweep.exercise(
                mvc,
                ReferenceSweep.calls(mappings, this::ownValueFor, ours, theirs, json::writeValueAsString),
                agent,
                this::shows,
                body -> renewed(body, agent));
        leaks.addAll(references.leaks());
        for (Endpoint endpoint : EndpointSweep.endpoints(mappings, this::ownValueFor)) {
            if (endpoint.verb() == RequestMethod.GET) {
                MvcTestResult result = EndpointSweep.call(mvc, endpoint, agent);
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

    private static final Map<String, String> ACCEPTED = new TreeMap<>(Map.of(
            "POST /api/queue/filters", "a saved filter only narrows what the queue already lets its owner see",
            "POST /api/assets/import",
                    "import rows name the type, the company and the owner by text and are checked row by row",
            "POST /api/assets/import/check",
                    "import rows name the type, the company and the owner by text and are checked row by row",
            "POST /api/password-reset", "answers the same whether or not the address belongs to anyone"));

    private static final Map<String, String> UNEXERCISED = new TreeMap<>(Map.ofEntries(
            Map.entry("POST /api/contracts", "a contract names a service, which the body generator leaves empty"),
            Map.entry(
                    "POST /api/legal-holds", "a hold names a company or a request, and the body generator names both"),
            Map.entry("POST /api/queue/bulk", "the change is one of several shapes the body generator does not pick"),
            Map.entry("POST /api/requests/{key}/announcements", "only incidents and changes announce"),
            Map.entry("POST /api/requests/{key}/move", "a request cannot move to the service it is already in"),
            Map.entry("POST /api/services", "the body generator fills the new service's key with a request key"),
            Map.entry("POST /api/services/{itServiceKey}/requests", "staff raising a request own no assets to link"),
            Map.entry(
                    "POST /api/services/{key}/automation/rules",
                    "the actions are one of several shapes the body generator does not pick"),
            Map.entry(
                    "PUT /api/services/{key}/automation/rules/{id}",
                    "the actions are one of several shapes the body generator does not pick"),
            Map.entry("POST /api/services/{key}/files", "publishing a file waits for another lead to approve it"),
            Map.entry(
                    "PUT /api/account/approval-delegate",
                    "the delegate must be staff, which the sweep's own customer is not")));

    private String renewed(String body, RequestPostProcessor as) {
        String attachment = owned.getOrDefault("attachment", "");
        return body.contains(attachment) ? body.replace(attachment, attachment(as, "renewed")) : body;
    }

    private boolean shows(MvcTestResult result) {
        String body = body(result);
        return result.getResponse().getStatus() != HttpStatus.NOT_FOUND.value() && body.contains(MARK);
    }

    private void fillTheService(
            RequestPostProcessor admin, RequestPostProcessor theirAgent, RequestPostProcessor customer) {
        created(post("/api/services", Map.of("key", SERVICE, "name", "A のサービス", "description", ""), admin));
        created(post("/api/services", Map.of("key", OTHER_SERVICE, "name", "B のサービス", "description", ""), admin));
        typeId = type(SERVICE, "相談", admin);
        owned.put("type", type(OTHER_SERVICE, "相談", admin));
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
        String ownOrganization = read(created(post("/api/organizations", Map.of("name", "B のお客様の会社"), admin)), "$.id");
        for (String email : List.of(OWN_CUSTOMER, OWN_PARTICIPANT)) {
            signedIn(email, "B のお客様", "CUSTOMER");
            created(post("/api/organizations/" + ownOrganization + "/members", Map.of("email", email), admin));
        }
        owned.put("organization", ownOrganization);
        openPortalOnlyTo(OTHER_SERVICE, List.of(), List.of(ownOrganization), admin);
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
        ids.put("attachment", attachment(theirAgent, MARK));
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

    private void fillTheReferences(RequestPostProcessor admin, RequestPostProcessor agent) {
        RequestPostProcessor ownCustomer = signedIn(OWN_CUSTOMER, "B のお客様", "CUSTOMER");
        String ownOrganization = owned.getOrDefault("organization", "");
        owned.put(
                "company",
                jdbc.sql("SELECT company_id::text FROM organizations WHERE id = :id::uuid")
                        .param("id", ownOrganization)
                        .query(String.class)
                        .single());
        askForApprovalOnArrival(OTHER_SERVICE, List.of("agentleak.b@example.com"), admin);
        owned.put("request", submitOwn(ownCustomer));
        owned.put("other-request", submitOwn(ownCustomer));
        owned.put("attachment", attachment(agent, "B"));
        String assetType = read(
                created(post("/api/asset-types", Map.of("name", "B のお客様の PC", "attributes", List.of()), admin)),
                "$.id");
        Map<String, @Nullable Object> asset = new HashMap<>();
        asset.put("typeId", assetType);
        asset.put("name", "B-001");
        asset.put("owner", null);
        asset.put("attributes", Map.of());
        asset.put("customer", Map.of("kind", "ORGANIZATION", "id", ownOrganization));
        owned.put("asset", read(created(post("/api/assets", asset, agent)), "$.id"));
        asset.put("name", "B-002");
        owned.put("other-asset", read(created(post("/api/assets", asset, agent)), "$.id"));
        owned.put(
                "task",
                read(
                        created(post(
                                "/api/requests/" + owned.get("request") + "/tasks", Map.of("title", "B の作業"), agent)),
                        "$.id"));
        Map<String, @Nullable Object> team = new HashMap<>();
        team.put("memberIds", List.of());
        team.put("assignment", "MANUAL");
        team.put("digestAddress", null);
        team.put("name", MARK + "のチーム");
        String theirTeam = read(created(post(teamsOf(SERVICE), team, admin)), "$.id");
        team.put("name", "B のチーム");
        owned.put("team", read(created(post(teamsOf(OTHER_SERVICE), team, admin)), "$.id"));

        theirs.put(Reference.REQUEST, ids.getOrDefault("request", ""));
        theirs.put(Reference.REQUEST_TYPE, typeId);
        theirs.put(Reference.SERVICE, SERVICE);
        theirs.put(Reference.ORGANIZATION, ids.getOrDefault("organization", ""));
        theirs.put(Reference.COMPANY, ids.getOrDefault("company", ""));
        theirs.put(Reference.CUSTOMER, idOf(CUSTOMER));
        theirs.put(Reference.CUSTOMER_EMAIL, CUSTOMER);
        theirs.put(Reference.ATTACHMENT, ids.getOrDefault("attachment", ""));
        theirs.put(Reference.ASSET, ids.getOrDefault("asset", ""));
        theirs.put(Reference.ASSET_TYPE, assetType);
        theirs.put(Reference.TEAM, theirTeam);
        ours.put(Reference.REQUEST, owned.getOrDefault("other-request", ""));
        ours.put(Reference.REQUEST_TYPE, owned.getOrDefault("type", ""));
        ours.put(Reference.SERVICE, OTHER_SERVICE);
        ours.put(Reference.ORGANIZATION, ownOrganization);
        ours.put(Reference.COMPANY, owned.getOrDefault("company", ""));
        ours.put(Reference.CUSTOMER, idOf(OWN_CUSTOMER));
        ours.put(Reference.CUSTOMER_EMAIL, OWN_PARTICIPANT);
        ours.put(Reference.ATTACHMENT, owned.getOrDefault("attachment", ""));
        ours.put(Reference.ASSET, owned.getOrDefault("other-asset", ""));
        ours.put(Reference.ASSET_TYPE, assetType);
        ours.put(Reference.TEAM, owned.getOrDefault("team", ""));
    }

    private String submitOwn(RequestPostProcessor ownCustomer) {
        return read(
                created(post(
                        "/api/services/" + OTHER_SERVICE + "/requests",
                        Map.of(
                                "requestTypeId",
                                owned.getOrDefault("type", ""),
                                "summary",
                                "B の依頼",
                                "details",
                                "B の依頼",
                                "answers",
                                Map.of()),
                        ownCustomer)),
                "$.key");
    }

    private String ownValueFor(String name, String before) {
        if (name.equals("key") || name.equals("itServiceKey") || name.equals("requestKey")) {
            return before.startsWith("/api/services/") ? OTHER_SERVICE : owned.getOrDefault("request", "");
        }
        if (name.equals("typeId")) {
            return owned.getOrDefault("type", "");
        }
        if (name.equals("token") || name.equals("secret")) {
            return "not-a-secret";
        }
        return switch (EndpointSweep.ownerOf(before)) {
            case "request-types" -> owned.getOrDefault("type", "");
            case "assets" -> owned.getOrDefault("asset", "");
            case "attachments" -> owned.getOrDefault("attachment", "");
            case "tasks" -> owned.getOrDefault("task", "");
            case "teams" -> owned.getOrDefault("team", "");
            case "organizations" -> owned.getOrDefault("organization", "");
            case "customer-companies" -> owned.getOrDefault("company", "");
            case "request-keys" -> owned.getOrDefault("request", "");
            default -> UUID.randomUUID().toString();
        };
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
        assertThat(result).as(body(result)).hasStatus(HttpStatus.CREATED);
        return result;
    }

    private static void ok(MvcTestResult result) {
        assertThat(result.getResponse().getStatus() / 100).as(body(result)).isEqualTo(2);
    }
}
