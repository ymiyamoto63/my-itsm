package com.example.backend.asset;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.asset.application.SupportingAssets;
import com.example.backend.tenant.domain.TenantId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ServiceAssetApiTest extends ApiTest {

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
        admin = signedIn("support.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("support.agent@example.com", "担当者", "AGENT");
        alice = signedIn("support.alice@example.com", "アリス", "CUSTOMER");
        servers = type("支えるサーバー " + run, admin);
    }

    @Test
    void agentsRecordTheAssetsAServiceRestsOn() {
        String mail = service("支えるメール " + run, "TIER_1", admin);
        String portal = service("支えるポータル " + run, "TIER_3", admin);
        String mx = asset("MX-" + run, agent);
        String store = asset("STORE-" + run, agent);

        assertThat(link(mail, List.of(store, mx), agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(List.of(
                        Map.of("id", mx, "name", "MX-" + run, "typeName", "支えるサーバー " + run),
                        Map.of("id", store, "name", "STORE-" + run, "typeName", "支えるサーバー " + run))));
        assertThat(link(portal, List.of(store), agent)).hasStatusOk();

        assertThat(readAll(get(assetsOf(mail), agent), "$[*].name")).containsExactly("MX-" + run, "STORE-" + run);
        assertThat(readAll(get(servicesOf(store), agent), "$[*].name"))
                .containsExactly("支えるメール " + run, "支えるポータル " + run);
        assertThat(get(servicesOf(store), agent))
                .bodyJson()
                .extractingPath("$[0].tier")
                .isEqualTo("TIER_1");

        assertThat(link(mail, List.of(mx), agent)).hasStatusOk();
        assertThat(readAll(get(servicesOf(store), agent), "$[*].name")).containsExactly("支えるポータル " + run);
        assertThat(delete("/api/assets/" + mx, agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get(assetsOf(mail), agent)).bodyJson().isEqualTo("[]");
        assertThat(delete("/api/services/" + portal, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get(servicesOf(store), agent)).bodyJson().isEqualTo("[]");
    }

    @Test
    void onlyKnownAssetsOfKnownServicesAreLinked() {
        String mail = service("支えるメール " + run, "TIER_1", admin);
        String mx = asset("MX-" + run, agent);

        assertThat(link(mail, List.of(MISSING), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(link(MISSING, List.of(mx), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(assetsOf(MISSING), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(servicesOf(MISSING), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(link(
                        mail,
                        IntStream.rangeClosed(0, SupportingAssets.MAX_PER_SERVICE)
                                .mapToObj(i -> asset("MANY-" + run + "-" + i, agent))
                                .toList(),
                        agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(assetsOf(mail), agent)).bodyJson().isEqualTo("[]");

        assertThat(get(assetsOf(mail), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(link(mail, List.of(mx), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(servicesOf(mx), alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void aServiceCanRestOnAsManyAssetsAsTheLimit() {
        String mail = service("支えるメール " + run, "TIER_1", admin);
        List<String> many = IntStream.range(0, SupportingAssets.MAX_PER_SERVICE)
                .mapToObj(i -> asset("LIMIT-" + run + "-" + i, agent))
                .toList();

        assertThat(link(mail, many, agent)).hasStatusOk();
        assertThat(readAll(get(assetsOf(mail), agent), "$[*].id")).hasSize(SupportingAssets.MAX_PER_SERVICE);
    }

    @Test
    void assetsOfAnotherServiceAccountStayHiddenAndKept() {
        String mail = service("支えるメール " + run, "TIER_1", admin);
        String branchEmail = "support" + run + ".branch@example.com";
        RequestPostProcessor branchAgent = signedIn(branchEmail, "拠点の担当者", "AGENT");
        serviceAccountOnlyFor("支える拠点 " + run, List.of(branchEmail), admin);
        String home = asset("HOME-" + run, agent);
        String branch = asset("BRANCH-" + run, branchAgent);

        assertThat(link(mail, List.of(branch), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(link(mail, List.of(branch), branchAgent)).hasStatusOk();
        assertThat(link(mail, List.of(home), agent)).hasStatusOk();

        assertThat(readAll(get(assetsOf(mail), agent), "$[*].name")).containsExactly("HOME-" + run);
        assertThat(readAll(get(assetsOf(mail), branchAgent), "$[*].name")).containsExactly("BRANCH-" + run);
        assertThat(readAll(get(assetsOf(mail), admin), "$[*].name")).containsExactly("BRANCH-" + run, "HOME-" + run);
        assertThat(get(servicesOf(branch), agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void servicesOfAnotherTenantStayHidden() {
        String slug = "supporting" + run;
        TenantId tenant = createTenant(slug);
        RequestPostProcessor theirAdmin = signedInAt(tenant, slug, "support.admin@example.com", "よその管理者", "ADMIN");
        String theirService = service("メール", "TIER_1", theirAdmin);
        String theirType = type("サーバー", theirAdmin);
        String theirAsset = assetOf(theirType, "MX", theirAdmin);
        assertThat(link(theirService, List.of(theirAsset), theirAdmin)).hasStatusOk();
        String mine = service("支えるメール " + run, "TIER_1", admin);

        assertThat(get(assetsOf(theirService), admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(link(theirService, List.of(), admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(link(mine, List.of(theirAsset), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(servicesOf(theirAsset), admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(assetsOf(theirService), theirAdmin), "$[*].name"))
                .containsExactly("MX");
    }

    private String type(String name, RequestPostProcessor as) {
        MvcTestResult created = post("/api/asset-types", Map.of("name", name, "attributes", List.of()), as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private String service(String name, String tier, RequestPostProcessor as) {
        MvcTestResult created = post("/api/services", Map.of("name", name, "description", "", "tier", tier), as);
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

    private MvcTestResult link(String service, List<String> assets, RequestPostProcessor as) {
        return put(assetsOf(service), Map.of("assetIds", assets), as);
    }

    private static String assetsOf(String service) {
        return "/api/services/" + service + "/assets";
    }

    private static String servicesOf(String asset) {
        return "/api/assets/" + asset + "/services";
    }
}
