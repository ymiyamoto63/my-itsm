package com.example.backend.asset;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.asset.application.AssetRelationBook;
import com.example.backend.tenant.domain.TenantId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class AssetRelationApiTest extends ApiTest {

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
        admin = signedIn("relation.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("relation.agent@example.com", "担当者", "AGENT");
        alice = signedIn("relation.alice@example.com", "アリス", "CUSTOMER");
        servers = type("サーバー " + run, admin);
    }

    @Test
    void agentsRecordWhatAnAssetDependsOn() {
        String app = asset(servers, "APP-" + run, agent);
        String db = asset(servers, "DB-" + run, agent);
        String host = asset(servers, "HOST-" + run, agent);

        MvcTestResult related = relate(app, db, "DEPENDS_ON", agent);
        assertThat(related)
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of(
                        "kind", "DEPENDS_ON",
                        "from", Map.of("id", app, "name", "APP-" + run, "typeName", "サーバー " + run),
                        "to", Map.of("id", db, "name", "DB-" + run, "typeName", "サーバー " + run))));
        String onHost = read(relate(db, host, "RUNS_ON", agent), "$.id");

        assertThat(readAll(get(relationsOf(db), agent), "$[*].kind")).containsExactly("DEPENDS_ON", "RUNS_ON");
        assertThat(readAll(get(relationsOf(app), agent), "$[*].to.name")).containsExactly("DB-" + run);
        assertThat(readAll(get(relationsOf(host), agent), "$[*].from.name")).containsExactly("DB-" + run);

        assertThat(delete(relationsOf(host) + "/" + onHost, agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get(relationsOf(db), agent), "$[*].kind")).containsExactly("DEPENDS_ON");
        assertThat(delete(relationsOf(host) + "/" + onHost, agent)).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(delete("/api/assets/" + db, agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get(relationsOf(app), agent)).bodyJson().isEqualTo("[]");
    }

    @Test
    void aRelationJoinsTwoDifferentAssetsOnce() {
        String app = asset(servers, "APP-" + run, agent);
        String db = asset(servers, "DB-" + run, agent);
        String other = asset(servers, "OTHER-" + run, agent);
        String relation = read(relate(app, db, "DEPENDS_ON", agent), "$.id");

        assertThat(relate(app, db, "PART_OF", agent)).hasStatus(HttpStatus.CONFLICT);
        assertThat(relate(db, app, "DEPENDS_ON", agent)).hasStatus(HttpStatus.CREATED);
        assertThat(relate(app, app, "DEPENDS_ON", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(relate(app, MISSING, "DEPENDS_ON", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(relate(MISSING, app, "DEPENDS_ON", agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(relate(app, other, "LIKES", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(delete(relationsOf(other) + "/" + relation, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(relationsOf(MISSING), agent)).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(get(relationsOf(app), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(relate(app, other, "DEPENDS_ON", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(relationsOf(app) + "/" + relation, alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void anAssetHoldsALimitedNumberOfRelations() {
        String hub = asset(servers, "HUB-" + run, agent);
        for (int i = 1; i < AssetRelationBook.MAX_PER_ASSET; i++) {
            assertThat(relate(asset(servers, "LEAF-" + run + "-" + i, agent), hub, "DEPENDS_ON", agent))
                    .hasStatus(HttpStatus.CREATED);
        }
        String last = asset(servers, "LAST-" + run, agent);
        assertThat(relate(hub, last, "DEPENDS_ON", agent)).hasStatus(HttpStatus.CREATED);
        String extra = asset(servers, "EXTRA-" + run, agent);
        assertThat(relate(hub, extra, "DEPENDS_ON", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(relate(extra, hub, "DEPENDS_ON", agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void relationsToAssetsOfAnotherServiceAccountStayHidden() {
        String branchEmail = "relation" + run + ".branch@example.com";
        RequestPostProcessor branchAgent = signedIn(branchEmail, "拠点の担当者", "AGENT");
        serviceAccountOnlyFor("関係の拠点 " + run, List.of(branchEmail), admin);
        String home = asset(servers, "HOME-" + run, agent);
        String branch = asset(servers, "BRANCH-" + run, branchAgent);

        assertThat(relate(home, branch, "DEPENDS_ON", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(relate(branch, home, "DEPENDS_ON", agent)).hasStatus(HttpStatus.NOT_FOUND);
        String relation = read(relate(home, branch, "DEPENDS_ON", admin), "$.id");

        assertThat(get(relationsOf(home), agent)).bodyJson().isEqualTo("[]");
        assertThat(delete(relationsOf(home) + "/" + relation, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(relationsOf(branch), branchAgent)).bodyJson().isEqualTo("[]");
        assertThat(readAll(get(relationsOf(home), admin), "$[*].id")).containsExactly(relation);
    }

    @Test
    void relationsOfAnotherTenantStayHidden() {
        String slug = "relations" + run;
        TenantId tenant = createTenant(slug);
        RequestPostProcessor theirAdmin = signedInAt(tenant, slug, "relation.agent@example.com", "よその担当", "ADMIN");
        String theirType = type("サーバー", theirAdmin);
        String theirApp = asset(theirType, "APP", theirAdmin);
        String theirDb = asset(theirType, "DB", theirAdmin);
        String theirRelation = read(relate(theirApp, theirDb, "DEPENDS_ON", theirAdmin), "$.id");
        String mine = asset(servers, "MINE-" + run, agent);

        assertThat(get(relationsOf(theirApp), admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(relate(mine, theirDb, "DEPENDS_ON", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(delete(relationsOf(theirApp) + "/" + theirRelation, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(relationsOf(mine) + "/" + theirRelation, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(relationsOf(theirApp), theirAdmin), "$[*].id")).containsExactly(theirRelation);
    }

    private String type(String name, RequestPostProcessor as) {
        MvcTestResult created = post("/api/asset-types", Map.of("name", name, "attributes", List.of()), as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private String asset(String type, String name, RequestPostProcessor as) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("typeId", type);
        body.put("name", name);
        body.put("owner", null);
        body.put("attributes", Map.of());
        MvcTestResult created = post("/api/assets", body, as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private MvcTestResult relate(String from, String to, String kind, RequestPostProcessor as) {
        return post(relationsOf(from), Map.of("targetId", to, "kind", kind), as);
    }

    private static String relationsOf(String asset) {
        return "/api/assets/" + asset + "/relations";
    }
}
