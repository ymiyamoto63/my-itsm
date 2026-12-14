package com.example.backend.selfservice.announcement;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class AnnouncementMailApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private String run = "";
    private String itService = "";
    private String organizationA = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet() + "-" + UUID.randomUUID();
        admin = signedIn(email("admin"), "管理者", "ADMIN");
        agent = signedIn(email("agent"), "担当者", "AGENT");
        signedIn(email("alice"), "アリス", "CUSTOMER");
        signedIn(email("bob"), "ボブ", "CUSTOMER");
        signedIn(email("carol"), "キャロル", "CUSTOMER");
        itService = "AM" + RUNS.get();
        assertThat(post("/api/services", Map.of("key", itService, "name", "回線 " + itService, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        organizationA = organization("メールの組織 A " + run, email("alice"));
        String organizationB = organization("メールの組織 B " + run, email("bob"));
        openPortalOnlyTo(itService, List.of(), List.of(organizationA, organizationB), admin);
    }

    @Test
    @Requirement(
            id = "R69-0-358",
            value = "メールで送れるのはサービスのお知らせだけで、そのサービスを使えるお客様 (見せる顧客を選んでいればその顧客のお客様だけ) に届き、送った人数が監査ログに残る")
    void mailingAnAnnouncementTellsTheCustomersWhoCanUseTheService() {
        String id = create(body(itService, "回線が切れています", "OUTAGE"));

        assertThat(post("/api/announcements/" + id + "/mail", Map.of(), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.recipients")
                .isEqualTo(2);

        for (String who : List.of("alice", "bob")) {
            List<ReceivedMail> received = mailsAbout(email(who), "回線が切れています");
            assertThat(received).hasSize(1);
            assertThat(received.getFirst().subject()).isEqualTo("[障害] 回線 " + itService + ": 回線が切れています " + run);
            assertThat(received.getFirst().text())
                    .contains("回線 " + itService + " についてのお知らせです。")
                    .contains("期間: 2026/12/01 09:00 〜 2026/12/01 11:00")
                    .contains("復旧を急いでいます。")
                    .contains("/status");
        }
        assertThat(mailsAbout(email("carol"), "回線が切れています")).isEmpty();
        assertThat(mailsAbout(email("agent"), "回線が切れています")).isEmpty();
        assertThat(readAll(get("/api/announcements", admin), "$[?(@.id == '" + id + "')].notifiedAt"))
                .doesNotContainNull()
                .hasSize(1);
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(get("/api/audit-log?area=HELP_CENTER", admin)),
                        "$.entries[?(@.subject == '回線が切れています " + run
                                + "' && @.action == 'ANNOUNCEMENT_NOTIFIED')].changes[*]"))
                .containsExactly(Map.of("field", "recipients", "before", "", "after", "2 人"));
    }

    @Test
    @Requirement(id = "R69-0-358")
    void anAnnouncementNamingCustomersIsMailedOnlyToTheirMembers() {
        Map<String, @Nullable Object> narrowed = body(itService, "A の拠点の工事", "MAINTENANCE");
        narrowed.put("customers", List.of(Map.of("kind", "ORGANIZATION", "id", organizationA)));
        String id = create(narrowed);

        assertThat(post("/api/announcements/" + id + "/mail", Map.of(), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.recipients")
                .isEqualTo(1);

        assertThat(mailsAbout(email("alice"), "A の拠点の工事")).hasSize(1);
        assertThat(mailsAbout(email("bob"), "A の拠点の工事")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-358")
    void onlyStewardsMailAnnouncementsOfAService() {
        String everywhere = create(body(null, "全体のお知らせ", "INFO"));
        String ofService = create(body(itService, "サービスのお知らせ", "INFO"));

        assertThat(post("/api/announcements/" + everywhere + "/mail", Map.of(), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/announcements/" + ofService + "/mail", Map.of(), agent))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/announcements/" + UUID.randomUUID() + "/mail", Map.of(), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get("/api/announcements", admin), "$[?(@.id == '" + ofService + "')].notifiedAt"))
                .containsExactly((String) null);
    }

    private String create(Map<String, @Nullable Object> body) {
        return read(post("/api/announcements", body, admin), "$.id");
    }

    private List<ReceivedMail> mailsAbout(String to, String title) {
        return mailpit.receivedBy(to).stream()
                .filter(mail -> mail.subject().endsWith(title + " " + run))
                .toList();
    }

    private Map<String, @Nullable Object> body(@Nullable String key, String title, String tone) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("itServiceKey", key);
        body.put("title", title + " " + run);
        body.put("body", "復旧を急いでいます。");
        body.put("tone", tone);
        body.put("startsAt", Instant.parse("2026-12-01T00:00:00Z").toString());
        body.put("endsAt", Instant.parse("2026-12-01T02:00:00Z").toString());
        return body;
    }

    private String organization(String name, String member) {
        String id = read(post("/api/organizations", Map.of("name", name), admin), "$.id");
        assertThat(post("/api/organizations/" + id + "/members", Map.of("email", member), admin))
                .hasStatus(HttpStatus.CREATED);
        return id;
    }

    private String email(String who) {
        return "mail" + run.substring(0, run.indexOf('-')) + "." + who + "@example.com";
    }
}
