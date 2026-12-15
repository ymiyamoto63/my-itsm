package com.example.backend.selfservice.announcement;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.selfservice.announcement.application.AnnouncementBoard;
import com.example.backend.selfservice.announcement.domain.AnnouncementDraft;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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

class AnnouncementApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String itServiceKey = "";
    private String otherKey = "";
    private String stamp = "";
    private final Instant now = Instant.now();

    @BeforeEach
    void setUp() {
        admin = signedIn("news.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("news.agent@example.com", "担当者", "AGENT");
        alice = signedIn("news.alice@example.com", "アリス", "CUSTOMER");
        int run = RUNS.incrementAndGet();
        stamp = "お知らせ" + run;
        itServiceKey = "AN" + run;
        otherKey = "AO" + run;
        for (String key : List.of(itServiceKey, otherKey)) {
            assertThat(post("/api/services", Map.of("key", key, "name", "サービス", "description", ""), admin))
                    .hasStatus(HttpStatus.CREATED);
        }
    }

    @Test
    @Requirement(id = "R69-0-355")
    void theStatusPageShowsAnItServiceAboutThisSystemOnlyWhileItHasAnAnnouncement() {
        String keys = "$.services[*].itServiceKey";

        assertThat(readAll(get("/api/service-status", alice), keys)).doesNotContain(itServiceKey);

        create(body(itServiceKey, stamp + " 夜間の作業", "MAINTENANCE", now.plus(1, ChronoUnit.DAYS), null));

        assertThat(readAll(get("/api/service-status", alice), keys)).contains(itServiceKey);
    }

    @Test
    @Requirement(id = "R69-0-353", value = "お客様には、期間の間だけ、ヘルプセンター全体のお知らせと使えるサービスのお知らせが出る")
    void customersSeeTheAnnouncementsShownNowForTheHelpCenterAndTheirItService() {
        create(body(null, stamp + " 全体", "OUTAGE", now.minus(1, ChronoUnit.HOURS), null));
        create(body(
                itServiceKey,
                stamp + " このサービス",
                "MAINTENANCE",
                now.minus(1, ChronoUnit.MINUTES),
                now.plus(1, ChronoUnit.HOURS)));
        create(body(otherKey, stamp + " 別のサービス", "INFO", now.minus(1, ChronoUnit.MINUTES), null));
        create(body(itServiceKey, stamp + " まだ", "INFO", now.plus(1, ChronoUnit.HOURS), null));
        create(body(
                itServiceKey,
                stamp + " 終わった",
                "INFO",
                now.minus(2, ChronoUnit.HOURS),
                now.minus(1, ChronoUnit.MINUTES)));

        assertThat(mine(get("/api/announcements/current?itService=" + itServiceKey, alice)))
                .containsExactly(stamp + " このサービス", stamp + " 全体");
        assertThat(mine(get("/api/announcements/current", alice))).containsExactly(stamp + " 全体");
        assertThat(get("/api/announcements/current?itService=NONE", alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/announcements/current", anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mine(get("/api/announcements", admin))).hasSize(5);
        assertThat(readAll(get("/api/announcements", agent), "$[*].title")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-353")
    void customersDoNotSeeTheAnnouncementsOfAItServiceTheyCannotUse() {
        signedIn("news.bob@example.com", "ボブ", "CUSTOMER");
        openPortalOnlyTo(otherKey, List.of("news.bob@example.com"), List.of(), admin);
        create(body(otherKey, stamp + " 契約先だけ", "OUTAGE", now.minus(1, ChronoUnit.MINUTES), null));

        assertThat(get("/api/announcements/current?itService=" + otherKey, alice))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mine(get("/api/announcements/current?itService=" + otherKey, agent)))
                .containsExactly(stamp + " 契約先だけ");
    }

    @Test
    @Requirement(
            id = "R69-0-355",
            value = "稼働状況は、使えるサービスごとに、出ているお知らせからいまの状態 (正常・メンテナンス中・障害) と 30 日以内の障害とメンテナンスの予定を出し、障害から順に並べる")
    void theStatusPageShowsTheConditionAndTheComingWorkOfTheItServicesTheViewerCanUse() {
        create(body(null, stamp + " 全体", "INFO", now.minus(1, ChronoUnit.HOURS), null));
        create(body(itServiceKey, stamp + " 作業中", "MAINTENANCE", now.minus(1, ChronoUnit.MINUTES), null));
        create(body(itServiceKey, stamp + " 案内", "INFO", now.minus(1, ChronoUnit.MINUTES), null));
        create(body(itServiceKey, stamp + " 来月", "MAINTENANCE", now.plus(31, ChronoUnit.DAYS), null));
        create(body(itServiceKey, stamp + " 来週", "MAINTENANCE", now.plus(7, ChronoUnit.DAYS), null));
        create(body(itServiceKey, stamp + " 明日", "OUTAGE", now.plus(1, ChronoUnit.DAYS), null));
        create(body(itServiceKey, stamp + " 明日の案内", "INFO", now.plus(1, ChronoUnit.DAYS), null));
        create(body(otherKey, stamp + " 停止", "OUTAGE", now.minus(1, ChronoUnit.MINUTES), null));
        create(body(otherKey, stamp + " 作業", "MAINTENANCE", now.minus(1, ChronoUnit.MINUTES), null));

        MvcTestResult page = get("/api/service-status", alice);

        assertThat(page).hasStatusOk();
        assertThat(readAll(page, "$.general[*].title")).contains(stamp + " 全体");
        String service = "$.services[?(@.itServiceKey == '" + itServiceKey + "')]";
        assertThat(readAll(page, service + ".condition")).containsExactly("MAINTENANCE");
        assertThat(readAll(page, service + ".itServiceName")).containsExactly("サービス");
        assertThat(readAll(page, service + ".current[*].title"))
                .containsExactlyInAnyOrder(stamp + " 作業中", stamp + " 案内");
        assertThat(readAll(page, service + ".upcoming[*].title")).containsExactly(stamp + " 明日", stamp + " 来週");
        assertThat(readAll(page, "$.services[?(@.itServiceKey == '" + otherKey + "')].condition"))
                .containsExactly("OUTAGE");
        List<String> keys = readAll(page, "$.services[*].itServiceKey");
        assertThat(keys.indexOf(otherKey)).isLessThan(keys.indexOf(itServiceKey));
        assertThat(get("/api/service-status", anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Requirement(id = "R69-0-355")
    void theStatusPageLeavesOutTheItServicesTheViewerCannotUse() {
        signedIn("news.bob@example.com", "ボブ", "CUSTOMER");
        openPortalOnlyTo(itServiceKey, List.of("news.alice@example.com"), List.of(), admin);
        openPortalOnlyTo(otherKey, List.of("news.bob@example.com"), List.of(), admin);

        assertThat(readAll(get("/api/service-status", alice), "$.services[*].itServiceKey"))
                .contains(itServiceKey)
                .doesNotContain(otherKey);
        assertThat(readAll(get("/api/service-status", agent), "$.services[*].itServiceKey"))
                .contains(itServiceKey, otherKey);
        assertThat(readAll(
                        get("/api/service-status", alice),
                        "$.services[?(@.itServiceKey == '" + itServiceKey + "')].condition"))
                .containsExactly("OPERATIONAL");
    }

    @Test
    @Requirement(id = "R69-0-354", value = "見せる顧客を選んだサービスのお知らせは、その顧客企業か組織のお客様にだけ出て、選べるのは存在する顧客だけ")
    void anAnnouncementNamingCustomersIsShownOnlyToTheirMembers() {
        RequestPostProcessor bob = signedIn("news.bob@example.com", "ボブ", "CUSTOMER");
        String suffix = " " + UUID.randomUUID();
        String organizationA = organization("お知らせの組織 A" + suffix, "news.alice@example.com");
        String organizationB = organization("お知らせの組織 B" + suffix, "news.bob@example.com");
        String companyB = jdbc.sql("SELECT company_id::text FROM organizations WHERE id = :id::uuid")
                .param("id", organizationB)
                .query(String.class)
                .single();
        Map<String, Object> forA =
                body(itServiceKey, stamp + " A だけ", "OUTAGE", now.minus(1, ChronoUnit.MINUTES), null);
        forA.put("customers", List.of(Map.of("kind", "ORGANIZATION", "id", organizationA)));
        Map<String, Object> forB =
                body(itServiceKey, stamp + " B の企業", "MAINTENANCE", now.minus(1, ChronoUnit.MINUTES), null);
        forB.put("customers", List.of(Map.of("kind", "COMPANY", "id", companyB)));

        assertThat(readAll(create(forA), "$.customers[*].id")).containsExactly(organizationA);
        create(forB);

        String current = "/api/announcements/current?itService=" + itServiceKey;
        assertThat(mine(get(current, alice))).containsExactly(stamp + " A だけ");
        assertThat(mine(get(current, bob))).containsExactly(stamp + " B の企業");
        assertThat(mine(get(current, agent))).containsExactlyInAnyOrder(stamp + " A だけ", stamp + " B の企業");
        String condition = "$.services[?(@.itServiceKey == '" + itServiceKey + "')].condition";
        assertThat(readAll(get("/api/service-status", alice), condition)).containsExactly("OUTAGE");
        assertThat(readAll(get("/api/service-status", bob), condition)).containsExactly("MAINTENANCE");
        assertThat(body(get(current, alice))).doesNotContain(organizationA);
    }

    @Test
    @Requirement(id = "R69-0-354")
    void theCustomersOfAnAnnouncementAreChecked() {
        Map<String, Object> unknown = body(itServiceKey, stamp, "OUTAGE", now, null);
        unknown.put(
                "customers",
                List.of(Map.of("kind", "ORGANIZATION", "id", UUID.randomUUID().toString())));
        assertThat(create(unknown)).hasStatus(HttpStatus.BAD_REQUEST);

        String organizationName = "お知らせの組織 " + UUID.randomUUID();
        String organization = organization(organizationName, "news.alice@example.com");
        Map<String, Object> everywhere = body(null, stamp, "OUTAGE", now, null);
        everywhere.put("customers", List.of(Map.of("kind", "ORGANIZATION", "id", organization)));
        assertThat(create(everywhere)).hasStatus(HttpStatus.BAD_REQUEST);

        Map<String, Object> named = body(itServiceKey, stamp, "OUTAGE", now, null);
        String id = read(create(named), "$.id");
        named.put("customers", List.of(Map.of("kind", "ORGANIZATION", "id", organization)));
        assertThat(readAll(put("/api/announcements/" + id, named, admin), "$.customers[*].id"))
                .containsExactly(organization);
        named.put("customers", List.of());
        assertThat(readAll(put("/api/announcements/" + id, named, admin), "$.customers[*].id"))
                .isEmpty();

        MvcTestResult log = get("/api/audit-log?area=HELP_CENTER", admin);
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(log),
                        "$.entries[?(@.subject == '" + stamp + "' && @.action == 'ANNOUNCEMENT_CHANGED')].changes[*]"))
                .contains(
                        Map.of("field", "customers", "before", "", "after", organizationName),
                        Map.of("field", "customers", "before", organizationName, "after", ""));
    }

    @Test
    @Requirement(id = "R69-0-411", value = "1 つのお知らせの対象にできる顧客は 50 件まで")
    void anAnnouncementNamesAtMostFiftyCustomers() {
        String suffix = " " + UUID.randomUUID();
        List<Map<String, String>> customers = new ArrayList<>();
        for (int i = 0; i <= AnnouncementDraft.MAX_CUSTOMERS; i++) {
            String id = read(post("/api/organizations", Map.of("name", "対象の組織 " + i + suffix), admin), "$.id");
            customers.add(Map.of("kind", "ORGANIZATION", "id", id));
        }
        Map<String, Object> fifty = body(itServiceKey, stamp, "INFO", now, null);
        fifty.put("customers", customers.subList(0, AnnouncementDraft.MAX_CUSTOMERS));
        Map<String, Object> fiftyOne = body(itServiceKey, stamp, "INFO", now, null);
        fiftyOne.put("customers", customers);

        assertThat(readAll(create(fifty), "$.customers[*].id")).hasSize(AnnouncementDraft.MAX_CUSTOMERS);
        assertThat(create(fiftyOne)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-356", value = "管理者はお知らせを作り、変え、消せ、その変更は監査ログに残る")
    void adminsChangeAndDeleteAnnouncementsAndTheChangesAreAudited() {
        Instant start = Instant.parse("2026-12-01T00:00:00Z");
        String id = read(create(body(null, stamp, "MAINTENANCE", start, null)), "$.id");

        assertThat(put(
                        "/api/announcements/" + id,
                        body(itServiceKey, stamp, "OUTAGE", start, start.plus(2, ChronoUnit.HOURS)),
                        admin))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of(
                        "itServiceKey", itServiceKey,
                        "tone", "OUTAGE",
                        "startsAt", "2026-12-01T00:00:00Z",
                        "endsAt", "2026-12-01T02:00:00Z")));
        assertThat(put(
                        "/api/announcements/" + id,
                        body(itServiceKey, stamp, "OUTAGE", start, start.plus(2, ChronoUnit.HOURS)),
                        admin))
                .hasStatusOk();
        assertThat(delete("/api/announcements/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete("/api/announcements/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/announcements/" + id, body(null, stamp, "INFO", start, null), admin))
                .hasStatus(HttpStatus.NOT_FOUND);

        MvcTestResult log = get("/api/audit-log?area=HELP_CENTER", admin);
        String entries = "$.entries[?(@.subject == '" + stamp + "')]";
        assertThat(JsonPath.<List<String>>read(body(log), entries + ".action"))
                .containsExactly("ANNOUNCEMENT_DELETED", "ANNOUNCEMENT_CHANGED", "ANNOUNCEMENT_CREATED");
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(log),
                        "$.entries[?(@.subject == '" + stamp + "' && @.action == 'ANNOUNCEMENT_CHANGED')].changes[*]"))
                .containsExactly(
                        Map.of("field", "tone", "before", "MAINTENANCE", "after", "OUTAGE"),
                        Map.of("field", "scope", "before", "ヘルプセンター全体", "after", itServiceKey),
                        Map.of(
                                "field",
                                "period",
                                "before",
                                "2026-12-01T00:00:00Z 〜 ",
                                "after",
                                "2026-12-01T00:00:00Z 〜 2026-12-01T02:00:00Z"));
    }

    @Test
    @Requirement(id = "R69-0-357", value = "お知らせの件名は 100 文字、本文は 2000 文字までで、終わりは始まりより後にし、お知らせは全部で 200 件まで")
    void announcementsAreChecked() {
        assertThat(create(body(null, "", "INFO", now, null))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create(body(null, "あ".repeat(AnnouncementDraft.TITLE_LIMIT + 1), "INFO", now, null)))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create(body(null, "あ".repeat(AnnouncementDraft.TITLE_LIMIT), "INFO", now, null)))
                .hasStatus(HttpStatus.CREATED);
        Map<String, Object> longBody = body(null, stamp, "INFO", now, null);
        longBody.put("body", "あ".repeat(AnnouncementDraft.BODY_LIMIT + 1));
        assertThat(create(longBody)).hasStatus(HttpStatus.BAD_REQUEST);
        longBody.put("body", "あ".repeat(AnnouncementDraft.BODY_LIMIT));
        assertThat(create(longBody)).hasStatus(HttpStatus.CREATED);
        assertThat(create(body(null, stamp, "INFO", now, now))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create(body("NONE", stamp, "INFO", now, null))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/announcements", body(null, stamp, "INFO", now, null), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-357")
    void thereAreAtMostTwoHundredAnnouncements() {
        int existing = jdbc.sql("SELECT count(*) FROM announcements")
                .query(Integer.class)
                .single();
        jdbc.sql("""
                        INSERT INTO announcements (title, body, tone, starts_at)
                        SELECT :stamp, '', 'INFO', now() FROM generate_series(1, :rows)
                        """)
                .param("stamp", stamp)
                .param("rows", AnnouncementBoard.MAX_ANNOUNCEMENTS - existing - 1)
                .update();
        try {
            assertThat(create(body(null, stamp, "INFO", now, null))).hasStatus(HttpStatus.CREATED);
            assertThat(create(body(null, stamp, "INFO", now, null))).hasStatus(HttpStatus.BAD_REQUEST);
        } finally {
            jdbc.sql("DELETE FROM announcements WHERE title = :stamp")
                    .param("stamp", stamp)
                    .update();
        }
    }

    private String organization(String name, String member) {
        String id = read(post("/api/organizations", Map.of("name", name), admin), "$.id");
        assertThat(post("/api/organizations/" + id + "/members", Map.of("email", member), admin))
                .hasStatus(HttpStatus.CREATED);
        return id;
    }

    private MvcTestResult create(Map<String, Object> body) {
        return post("/api/announcements", body, admin);
    }

    private List<String> mine(MvcTestResult result) {
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].title").stream()
                .filter(title -> title.startsWith(stamp))
                .toList();
    }

    private static Map<String, Object> body(
            @Nullable String itServiceKey, String title, String tone, Instant startsAt, @Nullable Instant endsAt) {
        Map<String, Object> body = new HashMap<>();
        body.put("itServiceKey", itServiceKey);
        body.put("title", title);
        body.put("body", "本文");
        body.put("tone", tone);
        body.put("startsAt", startsAt.toString());
        body.put("endsAt", endsAt == null ? null : endsAt.toString());
        return body;
    }
}
