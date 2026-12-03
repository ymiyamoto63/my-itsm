package com.example.backend.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class TenantLeakTest extends ApiTest {

    private static final String OTHER = "leaky";
    private static final String MARK = "leakmark";
    private static final String PROJECT = "LEAKY";
    private static final Instant NOW = Instant.parse("2099-06-01T00:00:00Z");
    private static final Pattern VARIABLE = Pattern.compile("\\{([A-Za-z]+)}");
    private static final Set<String> PUBLIC_WITHOUT_TENANT_DATA = Set.of("/actuator/health");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    private final Map<String, String> ids = new HashMap<>();

    @Test
    void nothingOfAnotherTenantCanBeReadOrChanged() {
        var tenant = createTenant(OTHER);
        RequestPostProcessor theirAdmin = signedInAt(tenant, OTHER, "leak.admin@example.com", "管理者", "ADMIN");
        RequestPostProcessor theirCustomer = signedInAt(tenant, OTHER, "leak.customer@example.com", "お客様", "CUSTOMER");
        fillTheOtherTenant(theirAdmin, theirCustomer);
        String before = fingerprint(theirAdmin);

        RequestPostProcessor admin = signedIn("leak.admin@example.com", "管理者", "ADMIN");
        RequestPostProcessor agent = signedIn("leak.agent@example.com", "担当者", "AGENT");
        RequestPostProcessor customer = signedIn("leak.customer@example.com", "お客様", "CUSTOMER");

        List<String> leaks = new ArrayList<>();
        for (Endpoint endpoint : endpoints()) {
            for (RequestPostProcessor as : List.of(admin, agent, customer)) {
                MvcTestResult result = call(endpoint, as);
                if (result.getUnresolvedException() != null) {
                    continue;
                }
                String body = body(result);
                boolean notFound = result.getResponse().getStatus() == HttpStatus.NOT_FOUND.value();
                if (!notFound
                        && (body.contains(MARK)
                                || body.contains(PROJECT)
                                || ids.values().stream().anyMatch(body::contains))) {
                    leaks.add(endpoint + " showed " + body);
                }
                if (endpoint.reachesTheirData() && result.getResponse().getStatus() / 100 == 2) {
                    leaks.add(endpoint + " answered " + result.getResponse().getStatus());
                }
            }
        }

        assertThat(leaks).isEmpty();
        assertThat(fingerprint(theirAdmin)).isEqualTo(before);
    }

    @Test
    void everyEndpointIsTried() {
        assertThat(endpoints())
                .extracting(Endpoint::pattern)
                .contains(
                        "/api/requests/{key}",
                        "/api/projects/{key}/request-types/{id}",
                        "/api/assets/{id}",
                        "/api/alerts/{id}",
                        "/api/attachments/{id}",
                        "/api/projects/{key}/articles/{id}",
                        "/api/organizations/{id}/members",
                        "/api/services/{id}/open-requests");
    }

    private void fillTheOtherTenant(RequestPostProcessor admin, RequestPostProcessor customer) {
        created(post("/api/projects", Map.of("key", PROJECT, "name", MARK + "窓口", "description", MARK), admin));
        ids.put("type", type(MARK + "相談", "SERVICE_REQUEST", admin));
        String incidentType = type(MARK + "障害", "INCIDENT", admin);
        String problemType = type(MARK + "問題", "PROBLEM", admin);
        String changeType = type(MARK + "変更", "CHANGE", admin);
        ids.put("request", submit(ids.get("type"), customer));
        String incident = submit(incidentType, admin);
        String problem = submit(problemType, admin);
        String change = submit(changeType, admin);
        ok(put("/api/requests/" + ids.get("request") + "/labels", Map.of("labels", List.of(MARK)), admin));
        ok(put("/api/requests/" + incident + "/major-incident", Map.of(), admin));
        ok(put(
                "/api/requests/" + problem + "/problem-record",
                Map.of("rootCause", MARK, "workaround", MARK, "knownError", true),
                admin));
        ok(put(
                "/api/requests/" + change + "/change-plan",
                Map.of(
                        "risk",
                        "LOW",
                        "start",
                        NOW.plus(1, ChronoUnit.HOURS).toString(),
                        "end",
                        NOW.plus(2, ChronoUnit.HOURS).toString()),
                admin));
        ids.put("organization", read(created(post("/api/organizations", Map.of("name", MARK + "商事"), admin)), "$.id"));
        ids.put(
                "service",
                read(
                        created(post(
                                "/api/services",
                                Map.of("name", MARK + "メール", "description", "", "tier", "TIER_1"),
                                admin)),
                        "$.id"));
        String assetType = read(
                created(post("/api/asset-types", Map.of("name", MARK + "PC", "attributes", List.of()), admin)), "$.id");
        Map<String, Object> asset = new HashMap<>();
        asset.put("typeId", assetType);
        asset.put("name", MARK + "-001");
        asset.put("owner", null);
        asset.put("attributes", Map.of());
        ids.put("asset", read(created(post("/api/assets", asset, admin)), "$.id"));
        ids.put(
                "article",
                read(
                        created(post(
                                "/api/projects/" + PROJECT + "/articles",
                                Map.of("title", MARK, "body", MARK, "published", true),
                                admin)),
                        "$.id"));
        ids.put("attachment", attachment(admin));
        ok(post(
                "/api/requests/" + ids.get("request") + "/comments",
                Map.of("body", MARK, "internal", false, "attachmentIds", List.of(ids.get("attachment"))),
                admin));
        String intake = read(
                created(post("/api/projects/" + PROJECT + "/alert-integrations", Map.of("name", MARK + "監視"), admin)),
                "$.url");
        ids.put(
                "alert",
                read(
                        created(mvc.post()
                                .uri(URI.create(intake).getPath())
                                .with(inTenant(OTHER))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"summary\": \"" + MARK + "\"}")
                                .exchange()),
                        "$.alert"));
    }

    private String fingerprint(RequestPostProcessor admin) {
        return body(get("/api/requests/" + ids.get("request"), admin))
                + body(get("/api/requests/" + ids.get("request") + "/activity", admin))
                + body(get("/api/projects/" + PROJECT, admin))
                + body(get("/api/assets/" + ids.get("asset"), admin))
                + body(get("/api/alerts/" + ids.get("alert"), admin));
    }

    private List<Endpoint> endpoints() {
        List<Endpoint> endpoints = new ArrayList<>();
        mappings.getHandlerMethods().forEach((info, method) -> {
            if (method.getReturnType().getParameterType().equals(SseEmitter.class)) {
                return;
            }
            for (RequestMethod verb : verbsOf(info)) {
                for (String pattern : info.getPatternValues()) {
                    if (!PUBLIC_WITHOUT_TENANT_DATA.contains(pattern)) {
                        endpoints.add(new Endpoint(verb, pattern, fill(pattern)));
                    }
                }
            }
        });
        return endpoints;
    }

    private static Set<RequestMethod> verbsOf(RequestMappingInfo info) {
        Set<RequestMethod> verbs = info.getMethodsCondition().getMethods();
        return verbs.isEmpty() ? Set.of(RequestMethod.GET) : verbs;
    }

    private String fill(String pattern) {
        StringBuilder path = new StringBuilder();
        Matcher variable = VARIABLE.matcher(pattern);
        while (variable.find()) {
            String before = pattern.substring(0, variable.start());
            variable.appendReplacement(path, Matcher.quoteReplacement(valueFor(variable.group(1), before)));
        }
        variable.appendTail(path);
        return path.toString();
    }

    private String valueFor(String name, String before) {
        if (name.equals("key")) {
            return before.startsWith("/api/projects/") ? PROJECT : ids.getOrDefault("request", PROJECT + "-1");
        }
        if (name.equals("typeId")) {
            return ids.getOrDefault("type", UUID.randomUUID().toString());
        }
        if (name.equals("token") || name.equals("secret")) {
            return "not-a-secret-of-this-tenant";
        }
        String owner = before.substring(before.lastIndexOf('/', before.length() - 2) + 1, before.length() - 1);
        return switch (owner) {
            case "request-types" -> ids.getOrDefault("type", "");
            case "assets" -> ids.getOrDefault("asset", "");
            case "alerts" -> ids.getOrDefault("alert", "");
            case "attachments" -> ids.getOrDefault("attachment", "");
            case "articles" -> ids.getOrDefault("article", "");
            case "organizations" -> ids.getOrDefault("organization", "");
            case "services" -> ids.getOrDefault("service", "");
            default -> UUID.randomUUID().toString();
        };
    }

    private MvcTestResult call(Endpoint endpoint, RequestPostProcessor as) {
        var request = switch (endpoint.verb()) {
            case POST -> mvc.post();
            case PUT -> mvc.put();
            case PATCH -> mvc.patch();
            case DELETE -> mvc.delete();
            default -> mvc.get();
        };
        return request.uri(endpoint.path())
                .with(as)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .exchange();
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

    private record Endpoint(RequestMethod verb, String pattern, String path) {

        boolean reachesTheirData() {
            return pattern.contains("{");
        }

        @Override
        public String toString() {
            return verb + " " + path;
        }
    }
}
