package com.example.backend.selfservice.announcement;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class AnnouncementStewardApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();
    private static final Instant START = Instant.parse("2026-12-01T00:00:00Z");

    private RequestPostProcessor admin;
    private RequestPostProcessor lead;
    private RequestPostProcessor member;
    private String stamp = "";
    private String ownKey = "";
    private String otherKey = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        stamp = "委譲のお知らせ " + run;
        admin = signedIn("steward.admin@example.com", "管理者", "ADMIN");
        String leadEmail = "announcer" + run + ".lead@example.com";
        String memberEmail = "announcer" + run + ".member@example.com";
        lead = signedIn(leadEmail, "責任者 一郎", "AGENT");
        member = signedIn(memberEmail, "社員 花子", "AGENT");
        ownKey = "SA" + run;
        otherKey = "SB" + run;
        for (String key : List.of(ownKey, otherKey)) {
            assertThat(post("/api/services", Map.of("key", key, "name", "回線", "description", ""), admin))
                    .hasStatus(HttpStatus.CREATED);
        }
        handOnlyTo(ownKey, List.of(leadEmail, memberEmail), admin);
        setDepartmentRole(ownKey, leadEmail, "LEAD");
    }

    @Test
    @Requirement(id = "R62-1-1", value = "主管部の責任者は自部門のサービスのお知らせを作り、変え、メールで送り、消せる")
    void aLeadManagesTheAnnouncementsOfTheOwnDepartmentsServices() {
        String id = read(post("/api/announcements", body(ownKey, "MAINTENANCE"), lead), "$.id");
        assertThat(put("/api/announcements/" + id, body(ownKey, "OUTAGE"), lead))
                .hasStatusOk();
        assertThat(post("/api/announcements/" + id + "/mail", Map.of(), lead)).hasStatusOk();
        assertThat(readAll(get("/api/announcements", lead), "$[*].title")).containsExactly(stamp);

        assertThat(delete("/api/announcements/" + id, lead)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(
                        get("/api/audit-log?area=HELP_CENTER", admin),
                        "$.entries[?(@.subject == '" + stamp + "')].actor.displayName"))
                .containsExactly("責任者 一郎", "責任者 一郎", "責任者 一郎", "責任者 一郎");
    }

    @Test
    @Requirement(id = "R62-1-2", value = "責任者からは、ほかの部門のサービスのお知らせは見えず、ヘルプセンター全体のお知らせは管理者だけが扱う")
    void aLeadDoesNotSeeOrChangeOtherAnnouncements() {
        String others = read(post("/api/announcements", body(otherKey, "INFO"), admin), "$.id");
        String everywhere = read(post("/api/announcements", body(null, "INFO"), admin), "$.id");

        assertThat(readAll(get("/api/announcements", lead), "$[*].id")).doesNotContain(others, everywhere);
        for (String id : List.of(others, everywhere)) {
            assertThat(put("/api/announcements/" + id, body(ownKey, "INFO"), lead))
                    .hasStatus(HttpStatus.NOT_FOUND);
            assertThat(post("/api/announcements/" + id + "/mail", Map.of(), lead))
                    .hasStatus(HttpStatus.NOT_FOUND);
            assertThat(delete("/api/announcements/" + id, lead)).hasStatus(HttpStatus.NOT_FOUND);
        }
        assertThat(post("/api/announcements", body(otherKey, "INFO"), lead)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post("/api/announcements", body(null, "INFO"), lead)).hasStatus(HttpStatus.FORBIDDEN);

        String own = read(post("/api/announcements", body(ownKey, "INFO"), lead), "$.id");
        assertThat(put("/api/announcements/" + own, body(otherKey, "INFO"), lead))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/announcements/" + own, body(null, "INFO"), lead)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(readAll(get("/api/announcements", admin), "$[*].id")).contains(others, everywhere, own);
    }

    @Test
    @Requirement(id = "R62-1-3", value = "責任者でない社員はお知らせを扱えない")
    void otherStaffDoNotManageAnnouncements() {
        String own = read(post("/api/announcements", body(ownKey, "INFO"), admin), "$.id");

        assertThat(readAll(get("/api/announcements", member), "$[*].id")).isEmpty();
        assertThat(post("/api/announcements", body(ownKey, "INFO"), member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/announcements/" + own, body(ownKey, "OUTAGE"), member))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete("/api/announcements/" + own, member)).hasStatus(HttpStatus.NOT_FOUND);
    }

    private Map<String, @Nullable Object> body(@Nullable String key, String tone) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("itServiceKey", key);
        body.put("title", stamp);
        body.put("body", "夜間に作業します。");
        body.put("tone", tone);
        body.put("startsAt", START.toString());
        body.put("endsAt", null);
        return body;
    }
}
