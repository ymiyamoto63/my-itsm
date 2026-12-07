package com.example.backend.integration.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.integration.assistant.domain.AudienceKey;
import com.example.backend.integration.assistant.domain.Entitlement;
import com.example.backend.integration.assistant.domain.KnowledgeDocument;
import com.example.backend.integration.assistant.domain.SyncPlan;
import com.example.backend.platform.identity.domain.UserId;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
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
                .containsExactlyInAnyOrder(AudienceKey.PUBLIC, AudienceKey.STAFF);
        assertThat(validTo(entitlements, idOf(email("bob")), "SERVICE:")).isEqualTo(LocalDate.of(2999, 12, 31));
        assertThat(validTo(entitlements, idOf(email("alice")), "SERVICE:")).isNull();
        String openService = "SERVICE:" + serviceIdOf(openKey);
        assertThat(entitlements)
                .extracting(entitlement -> entitlement.key().value())
                .doesNotContain(openService);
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
        assertThat(second.changedDocuments().getFirst().audience()).containsExactly(AudienceKey.STAFF);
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

        sync.tick();

        assertThat(ids(store.last().changedDocuments())).contains("ARTICLE:" + article);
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
