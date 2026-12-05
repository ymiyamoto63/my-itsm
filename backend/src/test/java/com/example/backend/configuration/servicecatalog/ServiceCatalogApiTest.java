package com.example.backend.configuration.servicecatalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ServiceCatalogApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String stamp = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("catalog.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("catalog.agent@example.com", "担当者", "AGENT");
        alice = signedIn("catalog.alice@example.com", "アリス", "CUSTOMER");
        stamp = "サービス" + RUNS.incrementAndGet() + "-" + System.nanoTime();
    }

    @Test
    void everySupportDeskIsAServiceListedByTierAndName() {
        createService(stamp + " ろ", "TIER_2", admin);
        createService(stamp + " い", "TIER_2", admin);
        String first = createService(stamp + " は", "TIER_1", admin);

        assertThat(mine(get("/api/services", agent))).containsExactly(stamp + " は", stamp + " い", stamp + " ろ");
        assertThat(get("/api/services", agent))
                .bodyJson()
                .extractingPath("$[?(@.id == '" + first + "')].key")
                .isEqualTo(List.of(supportDeskKeyOf(first)));
        assertThat(get("/api/services", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/services", anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void adminsChangeTheTierAndTheChangeIsAudited() {
        String id = createService(stamp, "TIER_3", admin);

        assertThat(put("/api/services/" + id + "/tier", Map.of("tier", "TIER_1"), admin))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of("id", id, "name", stamp, "tier", "TIER_1")));
        assertThat(put("/api/services/" + id + "/tier", Map.of("tier", "TIER_1"), admin))
                .hasStatusOk();
        assertThat(put("/api/services/" + id + "/tier", Map.of("tier", "TIER_5"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/services/" + UUID.randomUUID() + "/tier", Map.of("tier", "TIER_1"), admin))
                .hasStatus(HttpStatus.NOT_FOUND);

        MvcTestResult log = get("/api/audit-log?area=SERVICES", admin);
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(log),
                        "$.entries[?(@.subject == '" + stamp + "' && @.action == 'SERVICE_CHANGED')].changes[*]"))
                .containsExactly(Map.of("field", "tier", "before", "TIER_3", "after", "TIER_1"));
    }

    @Test
    void theLeadsOfTheOwningDepartmentOwnAndManageTheService() {
        String key = "SC" + RUNS.incrementAndGet() + (System.nanoTime() % 100_000);
        assertThat(post("/api/support-desks", Map.of("key", key, "name", stamp, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        handOnlyTo(key, List.of("catalog.agent@example.com"), admin);
        String id = serviceIdOf(key);
        assertThat(put("/api/services/" + id + "/tier", Map.of("tier", "TIER_1"), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/services", agent))
                .bodyJson()
                .extractingPath("$[?(@.id == '" + id + "')].owners[*]")
                .isEqualTo(List.of());

        setDepartmentRole(key, "catalog.agent@example.com", "LEAD");
        assertThat(get("/api/services", agent))
                .bodyJson()
                .extractingPath("$[?(@.id == '" + id + "')].owners[*]")
                .isEqualTo(List.of(Map.of("id", idOf("catalog.agent@example.com"), "displayName", "担当者")));
        assertThat(put("/api/services/" + id + "/tier", Map.of("tier", "TIER_1"), agent))
                .hasStatusOk();
        assertThat(post("/api/services/" + id + "/options", Map.of("name", "追加の窓口", "description", ""), agent))
                .hasStatus(HttpStatus.CREATED);
        String other = createService(stamp + " 別", "TIER_2", admin);
        assertThat(put("/api/services/" + other + "/tier", Map.of("tier", "TIER_1"), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void aNewSupportDeskStartsWithTheStandardPlan() {
        String id = createService(stamp, "TIER_3", admin);

        assertThat(get("/api/services/" + id + "/offering", admin))
                .bodyJson()
                .extractingPath("$.plans[*].name")
                .isEqualTo(List.of("標準"));
    }

    private List<String> mine(MvcTestResult result) {
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].name").stream()
                .filter(name -> name.startsWith(stamp))
                .toList();
    }
}
