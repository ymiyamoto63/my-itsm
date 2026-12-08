package com.example.backend.integration.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.integration.assistant.domain.AudienceKey;
import com.example.backend.integration.assistant.domain.Entitlement;
import com.example.backend.integration.assistant.domain.KnowledgeDocument;
import com.example.backend.integration.assistant.domain.SyncPlan;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.UserId;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class AssistantSyncTest extends ApiTest {

    private static final List<String> CUSTOMERS = List.of("alice", "bob", "carol");

    @Autowired
    private AssistantSources sources;

    @Autowired
    private SyncedRecords records;

    private final RecordingStore store = new RecordingStore();
    private AssistantSync sync;
    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private String stamp = "";
    private String itServiceKey = "";
    private String articles = "";
    private String organizationA = "";
    private String organizationB = "";
    private String organizationC = "";

    @BeforeEach
    void setUp() {
        sync = new AssistantSync(sources, store, records, time);
        stamp = UUID.randomUUID().toString().substring(0, 8);
        admin = signedIn("sync.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("sync.agent@example.com", "担当者", "AGENT");
        CUSTOMERS.forEach(name -> signedIn(email(name), name, "CUSTOMER"));
        itServiceKey = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "同期", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        organizationA = organization("同期の組織 A " + stamp, email("alice"));
        organizationB = organization("同期の組織 B " + stamp, email("bob"));
        organizationC = organization("同期の組織 C " + stamp, email("carol"));
        openPortalOnlyTo(itServiceKey, List.of(), List.of(organizationA, organizationB, organizationC), admin);
        articles = "/api/services/" + itServiceKey + "/articles";
    }

    @Test
    void theKeysGiveTheAssistantExactlyTheArticlesThePortalShows() {
        String openKey = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", openKey, "name", "誰でも", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String openArticles = "/api/services/" + openKey + "/articles";
        List<String> written = List.of(
                articles + "/" + write("一般公開", "PUBLIC", List.of(), true),
                articles + "/" + write("契約者", "CONTRACTED", List.of(), true),
                articles + "/" + write("A だけ", "CUSTOMERS", List.of(organizationA), true),
                articles + "/" + write("B だけ", "CUSTOMERS", List.of(organizationB), true),
                articles + "/" + write("契約の切れた C だけ", "CUSTOMERS", List.of(organizationC), true),
                articles + "/" + write("スタッフだけ", "STAFF", List.of(), true),
                articles + "/" + write("下書き", "CONTRACTED", List.of(), false),
                openArticles + "/" + write(openArticles, "誰でも使える", "CONTRACTED", List.of(), true),
                openArticles + "/" + write(openArticles, "誰でも使える A だけ", "CUSTOMERS", List.of(organizationA), true));
        jdbc.sql("UPDATE contracts SET ends_on = DATE '2999-12-31' WHERE organization_id = CAST(:organization AS uuid)")
                .param("organization", organizationB)
                .update();
        jdbc.sql("UPDATE contracts SET ends_on = DATE '2000-01-02' WHERE organization_id = CAST(:organization AS uuid)")
                .param("organization", organizationC)
                .update();
        assertThat(post("/api/organizations/" + organizationA + "/members", Map.of("email", email("carol")), admin))
                .hasStatus(HttpStatus.CREATED);

        List<KnowledgeDocument> documents = sources.documents();
        List<Entitlement> entitlements = sources.entitlements();
        for (String name : CUSTOMERS) {
            Set<AudienceKey> keys = keysOf(entitlements, idOf(email(name)));
            for (String article : written) {
                KnowledgeDocument document = documentOf(documents, article.substring(article.lastIndexOf('/') + 1));
                boolean assistantSees =
                        document.published() && document.audience().stream().anyMatch(keys::contains);
                boolean portalShows = get(article, signedIn(email(name), name, "CUSTOMER"))
                                .getResponse()
                                .getStatus()
                        == HttpStatus.OK.value();
                assertThat(assistantSees)
                        .as("%s reading %s", name, document.title())
                        .isEqualTo(portalShows);
            }
        }
        assertThat(keysOf(entitlements, idOf("sync.agent@example.com")))
                .contains(AudienceKey.PUBLIC, new AudienceKey("DEPT:" + testDepartment()))
                .allSatisfy(key -> assertThat(
                                key.equals(AudienceKey.PUBLIC) || key.value().startsWith("DEPT:"))
                        .isTrue());
        assertThat(validTo(entitlements, idOf(email("bob")), "SERVICE:")).isEqualTo(LocalDate.of(2999, 12, 31));
        assertThat(validTo(entitlements, idOf(email("alice")), "SERVICE:")).isNull();
        String openService = "SERVICE:" + serviceIdOf(openKey);
        assertThat(entitlements)
                .extracting(entitlement -> entitlement.key().value())
                .doesNotContain(openService);
    }

    @Test
    void articlesAndResolvedRequestsReachExactlyTheStaffWhoCanOpenThem() {
        String department = jdbc.sql("INSERT INTO departments (name) VALUES (:name) RETURNING id")
                .param("name", "同期の主管部 " + stamp)
                .query(UUID.class)
                .single()
                .toString();
        RequestPostProcessor contractor = departmentMember("contractor", "CONTRACT", department);
        Map<String, RequestPostProcessor> staff = Map.of(
                "admin",
                admin,
                "agent",
                agent,
                "member",
                departmentMember("member", "REGULAR", department),
                "contractor",
                contractor);
        String ownService = openService();
        String systemService = openService();
        Map<String, String> screens = new HashMap<>();
        for (String service : List.of(ownService, systemService)) {
            String path = "/api/services/" + service + "/articles";
            for (String audience : List.of("PUBLIC", "CONTRACTED", "STAFF")) {
                String article = staffArticle(path, audience);
                screens.put("ARTICLE:" + article, path + "/" + article);
            }
            String key = resolvedRequest(service);
            screens.put("REQUEST:" + idOfRequest(key), "/api/requests/" + key);
        }
        jdbc.sql("UPDATE services SET department_id = CAST(:department AS uuid) WHERE key = :key")
                .param("department", department)
                .param("key", ownService)
                .update();
        String ownKey = ownService + "-1";
        String unresolvedKey = read(submit(openService(), "対応中"), "$.key");

        List<KnowledgeDocument> documents = sources.documents();
        List<Entitlement> entitlements = sources.entitlements();
        assertThat(ids(documents)).doesNotContain("REQUEST:" + idOfRequest(unresolvedKey));
        for (Map.Entry<String, RequestPostProcessor> person : staff.entrySet()) {
            Set<AudienceKey> keys = keysOf(entitlements, userOf(person.getKey()));
            screens.forEach((id, screen) -> {
                KnowledgeDocument document = documents.stream()
                        .filter(candidate -> candidate.id().equals(id))
                        .findFirst()
                        .orElseThrow();
                boolean assistantSees =
                        document.published() && document.audience().stream().anyMatch(keys::contains);
                boolean screenShows =
                        get(screen, person.getValue()).getResponse().getStatus() == HttpStatus.OK.value()
                                || helpCenterFinds(person.getValue(), id);
                assertThat(assistantSees)
                        .as("%s reading %s %s %s", person.getKey(), screen, document.audience(), keys)
                        .isEqualTo(screenShows);
            });
        }
        KnowledgeDocument own = documents.stream()
                .filter(candidate -> candidate.id().equals("REQUEST:" + idOfRequest(ownKey)))
                .findFirst()
                .orElseThrow();
        assertThat(String.join("\n", own.chunks())).contains("社内だけのメモ " + stamp).contains("解決済みの依頼 " + stamp);
        assertThat(own.path()).isEqualTo("/requests/" + ownKey);
        assertThat(get("/api/requests/" + ownKey, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/requests/" + ownKey, contractor)).hasStatusOk();
        assertThat(keysOf(entitlements, userOf("contractor")))
                .contains(AudienceKey.department(departmentId(department)));
    }

    private RequestPostProcessor departmentMember(String name, String role, String department) {
        RequestPostProcessor member = signedIn(userEmail(name), name, "AGENT");
        jdbc.sql("DELETE FROM department_members WHERE user_id = CAST(:user AS uuid)")
                .param("user", idOf(userEmail(name)))
                .update();
        jdbc.sql("""
                        INSERT INTO department_members (department_id, user_id, role)
                        VALUES (CAST(:department AS uuid), CAST(:user AS uuid), :role)
                        """)
                .param("department", department)
                .param("user", idOf(userEmail(name)))
                .param("role", role)
                .update();
        return member;
    }

    private String userOf(String name) {
        return switch (name) {
            case "admin" -> idOf("sync.admin@example.com");
            case "agent" -> idOf("sync.agent@example.com");
            default -> idOf(userEmail(name));
        };
    }

    private String userEmail(String name) {
        return "sync.staff." + name + "." + stamp + "@example.com";
    }

    private boolean helpCenterFinds(RequestPostProcessor viewer, String document) {
        return document.startsWith("ARTICLE:")
                && new String(
                                get("/api/help-center/search?q=" + stamp, viewer)
                                        .getResponse()
                                        .getContentAsByteArray(),
                                StandardCharsets.UTF_8)
                        .contains(document.substring("ARTICLE:".length()));
    }

    private String departmentOf(String service) {
        return jdbc.sql("SELECT department_id FROM services WHERE key = :key")
                .param("key", service)
                .query(UUID.class)
                .single()
                .toString();
    }

    private String staffArticle(String path, String audience) {
        MvcTestResult written = post(
                path,
                Map.of(
                        "title",
                        stamp + " " + audience,
                        "body",
                        "本文",
                        "published",
                        true,
                        "audience",
                        audience,
                        "customers",
                        List.of()),
                admin);
        assertThat(written).hasStatus(HttpStatus.CREATED);
        return read(written, "$.id");
    }

    private String resolvedRequest(String service) {
        String key = read(submit(service, "解決済みの依頼 " + stamp), "$.key");
        assertThat(post(
                        "/api/requests/" + key + "/comments",
                        Map.of("body", "社内だけのメモ " + stamp, "internal", true, "attachmentIds", List.of()),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        RequestPostProcessor alice = signedIn(email("alice"), "alice", "CUSTOMER");
        assertThat(post("/api/requests/" + key + "/resolve", Map.of(), alice)).hasStatusOk();
        return key;
    }

    private String openService() {
        String key = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", key, "name", "依頼の同期", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        return key;
    }

    private MvcTestResult submit(String service, String summary) {
        String type = read(
                post(
                        "/api/services/" + service + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        return post(
                "/api/services/" + service + "/requests",
                Map.of(
                        "requestTypeId",
                        type,
                        "summary",
                        summary,
                        "details",
                        "詳しく",
                        "answers",
                        Map.of(),
                        "attachmentIds",
                        List.of()),
                signedIn(email("alice"), "alice", "CUSTOMER"));
    }

    private String idOfRequest(String key) {
        return jdbc.sql("""
                        SELECT r.id FROM service_requests r JOIN services s ON s.id = r.service_id
                        WHERE s.key || '-' || r.number = :key
                        """).param("key", key).query(UUID.class).single().toString();
    }

    private static DepartmentId departmentId(String department) {
        return new DepartmentId(UUID.fromString(department));
    }

    @Test
    void sendsOnlyWhatChangedSinceTheLastSync() {
        String article = write("同期する記事", "CONTRACTED", List.of(), true);
        String alice = idOf(email("alice"));

        sync.synchronize();
        SyncPlan first = store.last();
        assertThat(ids(first.changedDocuments())).contains("ARTICLE:" + article);
        assertThat(keysOf(first.granted(), alice)).contains(AudienceKey.PUBLIC);

        sync.synchronize();
        assertThat(store.plans).hasSize(1);

        assertThat(put(
                        articles + "/" + article,
                        Map.of(
                                "title",
                                stamp + " 同期する記事",
                                "body",
                                "本文",
                                "published",
                                true,
                                "audience",
                                "STAFF",
                                "customers",
                                List.of()),
                        agent))
                .hasStatusOk();
        jdbc.sql("UPDATE contracts SET ends_on = DATE '2000-01-02' WHERE organization_id = CAST(:organization AS uuid)")
                .param("organization", organizationA)
                .update();
        sync.synchronize();
        SyncPlan second = store.last();
        assertThat(ids(second.changedDocuments())).containsExactly("ARTICLE:" + article);
        assertThat(second.changedDocuments().getFirst().audience())
                .containsExactly(new AudienceKey("DEPT:" + departmentOf(itServiceKey)));
        assertThat(second.revoked()).extracting(Entitlement::endUser).containsOnly(new UserId(UUID.fromString(alice)));
        assertThat(keysOf(second.revoked(), alice)).isNotEmpty().doesNotContain(AudienceKey.PUBLIC);
        assertThat(second.granted()).isEmpty();

        assertThat(delete(articles + "/" + article, agent)).hasStatus(HttpStatus.NO_CONTENT);
        sync.synchronize();
        assertThat(store.last().removedDocuments()).containsExactly("ARTICLE:" + article);
    }

    @Test
    void sendsTheChangesOnScheduleWhenSnowflakeIsConfigured() {
        String article = write("定期の同期", "PUBLIC", List.of(), true);
        String request = idOfRequest(resolvedRequest(openService()));

        sync.tick();

        assertThat(ids(store.last().changedDocuments())).contains("ARTICLE:" + article, "REQUEST:" + request);
    }

    @Test
    void sendsNothingWhenSnowflakeIsNotConfigured() {
        assertThat(write("設定の無い記事", "PUBLIC", List.of(), true)).isNotBlank();
        store.connected = false;

        sync.tick();

        assertThat(store.plans).isEmpty();
    }

    private String write(String title, String audience, List<String> organizations, boolean published) {
        return write(articles, title, audience, organizations, published);
    }

    private String write(String path, String title, String audience, List<String> organizations, boolean published) {
        MvcTestResult written = post(
                path,
                Map.of(
                        "title",
                        stamp + " " + title,
                        "body",
                        "本文",
                        "published",
                        published,
                        "audience",
                        audience,
                        "customers",
                        organizations.stream()
                                .map(id -> Map.of("kind", "ORGANIZATION", "id", id))
                                .toList()),
                agent);
        assertThat(written).hasStatus(HttpStatus.CREATED);
        return read(written, "$.id");
    }

    private String organization(String name, String member) {
        String id = read(post("/api/organizations", Map.of("name", name), admin), "$.id");
        assertThat(post("/api/organizations/" + id + "/members", Map.of("email", member), admin))
                .hasStatus(HttpStatus.CREATED);
        return id;
    }

    private String email(String name) {
        return "sync." + name + "." + stamp + "@example.com";
    }

    private static KnowledgeDocument documentOf(List<KnowledgeDocument> documents, String article) {
        return documents.stream()
                .filter(document -> document.id().equals("ARTICLE:" + article))
                .findFirst()
                .orElseThrow();
    }

    private static Set<AudienceKey> keysOf(Collection<Entitlement> entitlements, String user) {
        return entitlements.stream()
                .filter(entitlement -> entitlement.endUser().value().toString().equals(user))
                .map(Entitlement::key)
                .collect(Collectors.toSet());
    }

    private static @Nullable LocalDate validTo(Collection<Entitlement> entitlements, String user, String prefix) {
        return entitlements.stream()
                .filter(entitlement -> entitlement.endUser().value().toString().equals(user))
                .filter(entitlement -> entitlement.key().value().startsWith(prefix)
                        && !entitlement.key().value().contains("/"))
                .findFirst()
                .orElseThrow()
                .validTo();
    }

    private static List<String> ids(List<KnowledgeDocument> documents) {
        return documents.stream().map(KnowledgeDocument::id).toList();
    }

    private static final class RecordingStore implements AssistantStore {

        private final List<SyncPlan> plans = new ArrayList<>();
        private boolean connected = true;

        @Override
        public boolean isConnected() {
            return connected;
        }

        @Override
        public void apply(SyncPlan plan) {
            plans.add(plan);
        }

        private SyncPlan last() {
            return plans.getLast();
        }
    }
}
