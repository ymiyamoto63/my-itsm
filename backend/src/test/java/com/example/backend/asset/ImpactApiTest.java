package com.example.backend.asset;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.asset.application.ImpactAnalysis;
import com.example.backend.tenant.domain.TenantId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ImpactApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();
    private static final String MISSING = "00000000-0000-0000-0000-000000000000";

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String run = "";
    private String servers = "";

    @BeforeEach
    void setUp() {
        run = String.valueOf(RUNS.incrementAndGet());
        admin = signedIn("impact.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("impact.agent@example.com", "担当者", "AGENT");
        alice = signedIn("impact.alice@example.com", "アリス", "CUSTOMER");
        servers = type("影響のサーバー " + run, admin);
    }

    @Test
    void aFailingAssetReachesEveryAssetAndServiceThatRestsOnIt() {
        String host = asset("HOST-" + run, agent);
        String db = asset("DB-" + run, agent);
        String app = asset("APP-" + run, agent);
        String web = asset("WEB-" + run, agent);
        String spare = asset("SPARE-" + run, agent);
        relate(db, host, "RUNS_ON");
        relate(app, db, "DEPENDS_ON");
        relate(web, app, "DEPENDS_ON");
        relate(web, db, "DEPENDS_ON");
        relate(host, web, "PART_OF");
        relate(host, spare, "DEPENDS_ON");
        String mail = service("影響のメール " + run, "TIER_1");
        String portal = service("影響のポータル " + run, "TIER_3");
        String unrelated = service("影響のない " + run, "TIER_1");
        support(portal, List.of(web));
        support(mail, List.of(app, host));
        support(unrelated, List.of(spare));

        MvcTestResult impact = get(impactOf(host), agent);

        assertThat(impact).hasStatusOk();
        assertThat(readAll(impact, "$.assets[*].name")).containsExactly("DB-" + run, "APP-" + run, "WEB-" + run);
        assertThat(impact).bodyJson().extractingPath("$.assets[2].distance").isEqualTo(2);
        assertThat(impact).bodyJson().extractingPath("$.truncated").isEqualTo(false);
        assertThat(readAll(impact, "$.services[*].name")).containsExactly("影響のメール " + run, "影響のポータル " + run);
        assertThat(get(impactOf(web), agent))
                .bodyJson()
                .extractingPath("$.assets[0].name")
                .isEqualTo("HOST-" + run);
        assertThat(readAll(get(impactOf(spare), agent), "$.services[*].name"))
                .containsExactly("影響のない " + run, "影響のメール " + run, "影響のポータル " + run);
    }

    @Test
    void impactStopsAtTheDepthAndTheListedLimit() {
        List<String> chain = new ArrayList<>();
        chain.add(asset("CHAIN-" + run + "-0", agent));
        for (int i = 1; i <= ImpactAnalysis.MAX_DEPTH + 1; i++) {
            chain.add(asset("CHAIN-" + run + "-" + i, agent));
            relate(chain.get(i), chain.get(i - 1), "DEPENDS_ON");
        }
        String far = service("遠いサービス " + run, "TIER_2");
        String near = service("近いサービス " + run, "TIER_2");
        support(far, List.of(chain.get(ImpactAnalysis.MAX_DEPTH + 1)));
        support(near, List.of(chain.get(ImpactAnalysis.MAX_DEPTH)));

        MvcTestResult impact = get(impactOf(chain.getFirst()), agent);
        assertThat(readAll(impact, "$.assets[*].name")).hasSize(ImpactAnalysis.MAX_DEPTH);
        assertThat(readAll(impact, "$.services[*].name")).containsExactly("近いサービス " + run);

        String hub = asset("HUB-" + run, agent);
        jdbc.sql("""
                        INSERT INTO assets (type_id, name, attributes, service_account_id)
                        SELECT :type, 'LEAF-' || :run || '-' || n, '[]'::jsonb, :account
                        FROM generate_series(1, :count) AS n
                        """)
                .param("type", UUID.fromString(servers))
                .param("run", run)
                .param("account", defaultServiceAccount().value())
                .param("count", ImpactAnalysis.MAX_LISTED)
                .update();
        jdbc.sql("""
                        INSERT INTO asset_relations (from_id, to_id, kind)
                        SELECT a.id, :hub, 'DEPENDS_ON' FROM assets a WHERE a.name LIKE 'LEAF-' || :run || '-%'
                        """).param("hub", UUID.fromString(hub)).param("run", run).update();
        MvcTestResult exact = get(impactOf(hub), agent);
        assertThat(readAll(exact, "$.assets[*].id")).hasSize(ImpactAnalysis.MAX_LISTED);
        assertThat(exact).bodyJson().extractingPath("$.truncated").isEqualTo(false);

        jdbc.sql("INSERT INTO asset_relations (from_id, to_id, kind) VALUES (:from, :hub, 'DEPENDS_ON')")
                .param("from", UUID.fromString(asset("EXTRA-" + run, agent)))
                .param("hub", UUID.fromString(hub))
                .update();
        MvcTestResult over = get(impactOf(hub), agent);
        assertThat(readAll(over, "$.assets[*].id")).hasSize(ImpactAnalysis.MAX_LISTED);
        assertThat(over).bodyJson().extractingPath("$.truncated").isEqualTo(true);
    }

    @Test
    void aRequestOnAFailingAssetSuggestsTheServicesItAffects() {
        String host = asset("HOST-" + run, agent);
        String app = asset("APP-" + run, agent);
        relate(app, host, "RUNS_ON");
        String mail = service("提案のメール " + run, "TIER_1");
        support(mail, List.of(app));
        String key = submit();

        assertThat(get(suggestedFor(key), agent)).bodyJson().isEqualTo("[]");
        assertThat(put("/api/requests/" + key + "/assets", Map.of("assetIds", List.of(host)), agent))
                .hasStatusOk();
        assertThat(readAll(get(suggestedFor(key), agent), "$[*].name")).containsExactly("提案のメール " + run);
        assertThat(put("/api/requests/" + key + "/services", Map.of("serviceIds", List.of(mail)), agent))
                .hasStatusOk();
        assertThat(get(suggestedFor(key), agent)).bodyJson().isEqualTo("[]");

        assertThat(get(suggestedFor(key), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(suggestedFor("IMP-999999"), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(impactOf(host), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(impactOf(MISSING), agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void impactFollowsOnlyAssetsTheViewerSees() {
        String branchEmail = "impact" + run + ".branch@example.com";
        RequestPostProcessor branchAgent = signedIn(branchEmail, "拠点の担当者", "AGENT");
        serviceAccountOnlyFor("影響の拠点 " + run, List.of(branchEmail), admin);
        String host = asset("HOST-" + run, agent);
        String branch = asset("BRANCH-" + run, branchAgent);
        String app = asset("APP-" + run, agent);
        assertThat(post("/api/assets/" + branch + "/relations", Map.of("targetId", host, "kind", "RUNS_ON"), admin))
                .hasStatus(HttpStatus.CREATED);
        relate(app, host, "RUNS_ON");
        String branchService = service("拠点のサービス " + run, "TIER_2");
        assertThat(put("/api/services/" + branchService + "/assets", Map.of("assetIds", List.of(branch)), branchAgent))
                .hasStatusOk();

        assertThat(readAll(get(impactOf(host), agent), "$.assets[*].name")).containsExactly("APP-" + run);
        assertThat(get(impactOf(host), agent))
                .bodyJson()
                .extractingPath("$.services")
                .isEqualTo(List.of());
        assertThat(readAll(get(impactOf(host), admin), "$.assets[*].name"))
                .containsExactly("APP-" + run, "BRANCH-" + run);
        assertThat(get(impactOf(branch), agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void theImpactOfAnotherTenantsAssetStaysHidden() {
        String slug = "impacts" + run;
        TenantId tenant = createTenant(slug);
        RequestPostProcessor theirAdmin = signedInAt(tenant, slug, "impact.admin@example.com", "よその管理者", "ADMIN");
        String theirType =
                read(post("/api/asset-types", Map.of("name", "サーバー", "attributes", List.of()), theirAdmin), "$.id");
        String theirAsset = assetOf(theirType, "HOST", theirAdmin);

        assertThat(get(impactOf(theirAsset), admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(impactOf(theirAsset), theirAdmin)).hasStatusOk();
    }

    private String type(String name, RequestPostProcessor as) {
        MvcTestResult created = post("/api/asset-types", Map.of("name", name, "attributes", List.of()), as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private String asset(String name, RequestPostProcessor as) {
        return assetOf(servers, name, as);
    }

    private String assetOf(String type, String name, RequestPostProcessor as) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("typeId", type);
        body.put("name", name);
        body.put("owner", null);
        body.put("attributes", Map.of());
        MvcTestResult created = post("/api/assets", body, as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private void relate(String from, String to, String kind) {
        assertThat(post("/api/assets/" + from + "/relations", Map.of("targetId", to, "kind", kind), agent))
                .hasStatus(HttpStatus.CREATED);
    }

    private String service(String name, String tier) {
        MvcTestResult created = post("/api/services", Map.of("name", name, "description", "", "tier", tier), admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private void support(String service, List<String> assets) {
        assertThat(put("/api/services/" + service + "/assets", Map.of("assetIds", assets), agent))
                .hasStatusOk();
    }

    private String submit() {
        String project = "IMP" + run;
        assertThat(post("/api/projects", Map.of("key", project, "name", "影響 " + run, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String typeId = read(
                post(
                        "/api/projects/" + project + "/request-types",
                        Map.of("name", "障害", "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                        admin),
                "$.id");
        MvcTestResult created = post(
                "/api/projects/" + project + "/requests",
                Map.of("requestTypeId", typeId, "summary", "止まった", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private static String impactOf(String asset) {
        return "/api/assets/" + asset + "/impact";
    }

    private static String suggestedFor(String key) {
        return "/api/requests/" + key + "/services/suggested";
    }
}
