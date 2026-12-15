package com.example.backend.itsm.change;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ChangeFreezeApiTest extends ApiTest {

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor customer;
    private Instant base = Instant.EPOCH;

    @BeforeEach
    void setUp() {
        admin = signedIn("freeze.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("freeze.agent@example.com", "担当者", "AGENT");
        customer = signedIn("freeze.customer@example.com", "お客様", "CUSTOMER");
        base = Instant.parse("3000-01-01T00:00:00Z")
                .plus(Math.floorMod(UUID.randomUUID().getMostSignificantBits(), 100_000L), ChronoUnit.DAYS);
    }

    @Test
    @Requirement(
            id = "R69-0-339",
            value = "変更の凍結期間は管理者だけが、100 文字までの名前と 92 日までの長さで足して消せ、スタッフは期間に重なる凍結期間を見られ、足し消しは監査ログに残る")
    void anAdminAddsAFreezeThatStaffSeeInTheRangeItOverlaps() {
        String name = "年末年始 " + UUID.randomUUID();
        String id = read(post("/api/change-freezes", freeze(name, base, base.plus(Duration.ofDays(7))), admin), "$.id");

        assertThat(get(range(base.minus(Duration.ofDays(1)), base.plusSeconds(1)), agent))
                .bodyJson()
                .isLenientlyEqualTo("""
                        [{"name": "%s", "start": "%s", "end": "%s"}]
                        """.formatted(name, base, base.plus(Duration.ofDays(7))));
        assertThat(readAll(get(range(base.minus(Duration.ofDays(1)), base), agent), "$[*].id"))
                .isEmpty();
        assertThat(readAll(get(range(base.plus(Duration.ofDays(7)), base.plus(Duration.ofDays(8))), agent), "$[*].id"))
                .isEmpty();
        assertThat(readAll(get(range(base.plus(Duration.ofDays(6)), base.plus(Duration.ofDays(8))), agent), "$[*].id"))
                .containsExactly(id);

        assertThat(delete("/api/change-freezes/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get(range(base, base.plus(Duration.ofDays(1))), agent), "$[*].id"))
                .isEmpty();
        assertThat(delete("/api/change-freezes/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);

        DateTimeFormatter shown =
                DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withZone(ZoneId.of("Asia/Tokyo"));
        String period = shown.format(base) + " 〜 " + shown.format(base.plus(Duration.ofDays(7)));
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(get("/api/audit-log?area=SERVICES", admin)), "$.entries[?(@.subject == '" + name + "')]"))
                .extracting(entry -> entry.get("action"))
                .containsExactly("CHANGE_FREEZE_REMOVED", "CHANGE_FREEZE_ADDED");
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(get("/api/audit-log?area=SERVICES", admin)),
                        "$.entries[?(@.subject == '" + name + "')].changes[*]"))
                .extracting(change -> change.get("field") + ":" + change.get("before") + ":" + change.get("after"))
                .containsExactly("changeFreezePeriod:" + period + ":", "changeFreezePeriod::" + period);
    }

    @Test
    @Requirement(id = "R69-0-339")
    void onlyAdminsAddOrRemoveAndOnlyStaffSeeFreezes() {
        Map<String, Object> freeze = freeze("凍結", base, base.plus(Duration.ofDays(1)));
        assertThat(post("/api/change-freezes", freeze, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(range(base, base.plus(Duration.ofDays(1))), customer)).hasStatus(HttpStatus.FORBIDDEN);
        String id = read(post("/api/change-freezes", freeze, admin), "$.id");
        assertThat(delete("/api/change-freezes/" + id, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete("/api/change-freezes/" + UUID.randomUUID(), admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-339")
    void aFreezeIsNamedAndLastsUpToNinetyTwoDays() {
        Instant end = base.plus(Duration.ofDays(1));
        assertThat(post("/api/change-freezes", freeze(" ", base, end), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/change-freezes", freeze("名".repeat(101), base, end), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/change-freezes", freeze("名".repeat(100), base, end), admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/change-freezes", freeze("逆", base, base), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/change-freezes", freeze("長い", base, base.plus(Duration.ofDays(92))), admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post(
                        "/api/change-freezes",
                        freeze("長すぎる", base, base.plus(Duration.ofDays(92)).plusSeconds(1)),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(range(base, base.plus(Duration.ofDays(366))), agent)).hasStatusOk();
        assertThat(get(range(base, base.plus(Duration.ofDays(366)).plusSeconds(1)), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(range(base, base), agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private static String range(Instant from, Instant to) {
        return "/api/change-freezes?from=" + from + "&to=" + to;
    }

    private static Map<String, Object> freeze(String name, Instant start, Instant end) {
        return Map.of("name", name, "start", start.toString(), "end", end.toString());
    }
}
