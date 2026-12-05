package com.example.backend.configuration.servicecatalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.configuration.servicecatalog.application.ServiceCatalog;
import com.example.backend.configuration.servicecatalog.domain.ItServiceDraft;
import com.jayway.jsonpath.JsonPath;
import java.util.HashMap;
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
    void staffSeeTheServicesByTierAndName() {
        create(stamp + " ろ", "TIER_2");
        create(stamp + " い", "TIER_2");
        create(stamp + " は", "TIER_1");

        assertThat(mine(get("/api/services", agent))).containsExactly(stamp + " は", stamp + " い", stamp + " ろ");
        assertThat(get("/api/services", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/services", anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void adminsChangeAndDeleteServicesAndTheChangesAreAudited() {
        String id = read(create(stamp, "TIER_3"), "$.id");

        assertThat(put("/api/services/" + id, body(stamp, "メールの送受信", "TIER_1"), admin))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(
                        Map.of("id", id, "name", stamp, "description", "メールの送受信", "tier", "TIER_1")));
        assertThat(put("/api/services/" + id, body(stamp, "メールの送受信", "TIER_1"), admin))
                .hasStatusOk();
        assertThat(put("/api/services/" + id, body(stamp, "", "TIER_1"), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete("/api/services/" + id, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete("/api/services/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete("/api/services/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/services/" + id, body(stamp, "", "TIER_1"), admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mine(get("/api/services", admin))).isEmpty();

        MvcTestResult log = get("/api/audit-log?area=SERVICES", admin);
        String entries = "$.entries[?(@.subject == '" + stamp + "')]";
        assertThat(JsonPath.<List<String>>read(body(log), entries + ".action"))
                .containsExactly("SERVICE_DELETED", "SERVICE_CHANGED", "SERVICE_CREATED");
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(log),
                        "$.entries[?(@.subject == '" + stamp + "' && @.action == 'SERVICE_CHANGED')].changes[*]"))
                .containsExactly(
                        Map.of("field", "description", "before", "", "after", "メールの送受信"),
                        Map.of("field", "tier", "before", "TIER_3", "after", "TIER_1"));
    }

    @Test
    void aServiceIsOwnedByAStaffMemberAndTheChangeIsAudited() {
        String agentId = idOf("catalog.agent@example.com");
        String adminId = idOf("catalog.admin@example.com");
        Map<String, Object> owned = new HashMap<>(body(stamp, "", "TIER_1"));
        owned.put("ownerId", agentId);
        String id = read(post("/api/services", owned, admin), "$.id");

        assertThat(get("/api/services", agent))
                .bodyJson()
                .extractingPath("$[?(@.id == '" + id + "')].owner")
                .isEqualTo(List.of(Map.of("id", agentId, "displayName", "担当者")));
        owned.put("ownerId", adminId);
        assertThat(put("/api/services/" + id, owned, admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.owner")
                .isEqualTo(Map.of("id", adminId, "displayName", "管理者"));
        owned.put("ownerId", idOf("catalog.alice@example.com"));
        assertThat(put("/api/services/" + id, owned, admin)).hasStatus(HttpStatus.BAD_REQUEST);
        owned.put("ownerId", UUID.randomUUID().toString());
        assertThat(put("/api/services/" + id, owned, admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        "/api/services",
                        Map.of(
                                "name",
                                stamp + " 別",
                                "description",
                                "",
                                "tier",
                                "TIER_1",
                                "ownerId",
                                owned.get("ownerId")),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/services/" + id, body(stamp, "", "TIER_1"), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.owner")
                .isNull();

        MvcTestResult log = get("/api/audit-log?area=SERVICES", admin);
        String entries = "$.entries[?(@.subject == '" + stamp + "')]";
        assertThat(JsonPath.<List<Map<String, String>>>read(body(log), entries + ".changes[?(@.field == 'owner')]"))
                .containsExactly(
                        Map.of("field", "owner", "before", "管理者", "after", ""),
                        Map.of("field", "owner", "before", "担当者", "after", "管理者"),
                        Map.of("field", "owner", "before", "", "after", "担当者"));
    }

    @Test
    void aServiceKeepsAnOwnerWhoIsNoLongerStaffUntilTheAdminChangesIt() {
        String email = "catalog.leaving" + System.nanoTime() + "@example.com";
        signedIn(email, "異動した人", "AGENT");
        String leaving = idOf(email);
        Map<String, Object> owned = new HashMap<>(body(stamp, "", "TIER_1"));
        owned.put("ownerId", leaving);
        String id = read(post("/api/services", owned, admin), "$.id");
        jdbc.sql("UPDATE users SET role = 'CUSTOMER' WHERE id = :id")
                .param("id", UUID.fromString(leaving))
                .update();

        owned.put("description", "説明を直した");
        assertThat(put("/api/services/" + id, owned, admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.owner.displayName")
                .isEqualTo("異動した人");
        Map<String, Object> other = new HashMap<>(body(stamp + " 別", "", "TIER_2"));
        other.put("ownerId", leaving);
        assertThat(post("/api/services", other, admin)).hasStatus(HttpStatus.BAD_REQUEST);
        String otherId = read(post("/api/services", body(stamp + " 別", "", "TIER_2"), admin), "$.id");
        assertThat(put("/api/services/" + otherId, other, admin)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void servicesAreChecked() {
        assertThat(post("/api/services", body("", "", "TIER_1"), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/services", body("あ".repeat(ItServiceDraft.NAME_LIMIT + 1), "", "TIER_1"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        "/api/services",
                        body(
                                (stamp + "い".repeat(ItServiceDraft.NAME_LIMIT)).substring(0, ItServiceDraft.NAME_LIMIT),
                                "",
                                "TIER_1"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post(
                        "/api/services",
                        body(stamp, "あ".repeat(ItServiceDraft.DESCRIPTION_LIMIT + 1), "TIER_1"),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        "/api/services",
                        body(stamp + " Mail", "あ".repeat(ItServiceDraft.DESCRIPTION_LIMIT), "TIER_1"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/services", body(stamp + " MAIL", "", "TIER_2"), admin))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(post("/api/services", body(stamp + " 別", "", "TIER_5"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        String other = read(create(stamp + " 別", "TIER_2"), "$.id");
        assertThat(put("/api/services/" + other, body(stamp + " mail", "", "TIER_2"), admin))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(post("/api/services", body(stamp + " 担当者", "", "TIER_1"), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void thereAreAtMostTwoHundredServices() {
        int existing =
                jdbc.sql("SELECT count(*) FROM services").query(Integer.class).single();
        jdbc.sql("""
                        INSERT INTO services (name, description, tier)
                        SELECT :stamp || ' ' || n, '', 'TIER_4' FROM generate_series(1, :rows) n
                        """)
                .param("stamp", stamp)
                .param("rows", ServiceCatalog.MAX_SERVICES - existing - 1)
                .update();
        try {
            assertThat(post("/api/services", body(stamp, "", "TIER_1"), admin)).hasStatus(HttpStatus.CREATED);
            assertThat(post("/api/services", body(stamp + " もう一つ", "", "TIER_1"), admin))
                    .hasStatus(HttpStatus.BAD_REQUEST);
        } finally {
            jdbc.sql("DELETE FROM services WHERE name LIKE :stamp || '%'")
                    .param("stamp", stamp)
                    .update();
        }
    }

    @Test
    void aServiceIsHandledByOneSupportDesk() {
        String key = "SVH" + RUNS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", key, "name", stamp + " サポート窓口", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        Map<String, Object> handled = new HashMap<>(body(stamp, "", "TIER_2"));
        handled.put("supportDesk", key);

        MvcTestResult created = post("/api/services", handled, admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(created).bodyJson().extractingPath("$.supportDesk.key").isEqualTo(key);
        assertThat(created).bodyJson().extractingPath("$.supportDesk.name").isEqualTo(stamp + " サポート窓口");
        String id = read(created, "$.id");

        handled.put("supportDesk", "NOPE" + RUNS.incrementAndGet());
        assertThat(put("/api/services/" + id, handled, admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/services/" + id, body(stamp, "", "TIER_2"), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.supportDesk")
                .isNull();
        List<Map<String, Object>> changes = JsonPath.read(
                body(get("/api/audit-log?area=SERVICES", admin)),
                "$.entries[?(@.subject == '" + stamp + "')].changes[?(@.field == 'supportDesk')]");
        assertThat(changes)
                .containsExactly(
                        Map.of("field", "supportDesk", "before", stamp + " サポート窓口", "after", ""),
                        Map.of("field", "supportDesk", "before", "", "after", stamp + " サポート窓口"));
    }

    private MvcTestResult create(String name, String tier) {
        MvcTestResult result = post("/api/services", body(name, "", tier), admin);
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return result;
    }

    private List<String> mine(MvcTestResult result) {
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].name").stream()
                .filter(name -> name.startsWith(stamp))
                .toList();
    }

    private static Map<String, String> body(String name, String description, String tier) {
        return Map.of("name", name, "description", description, "tier", tier);
    }
}
