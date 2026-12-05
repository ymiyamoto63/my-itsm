package com.example.backend.alerting.oncall;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class OnCallApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();
    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor customer;
    private String adminId = "";
    private String agentId = "";
    private String customerId = "";
    private String path = "";
    private String supportDeskKey = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("oncall.admin@example.com", "当番 管理者", "ADMIN");
        agent = signedIn("oncall.agent@example.com", "当番 担当者", "AGENT");
        customer = signedIn("oncall.customer@example.com", "当番 顧客", "CUSTOMER");
        adminId = idOf("oncall.admin@example.com");
        agentId = idOf("oncall.agent@example.com");
        customerId = idOf("oncall.customer@example.com");
        supportDeskKey = "OC" + KEYS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "当番", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        path = "/api/support-desks/" + supportDeskKey + "/on-call";
    }

    @Test
    void staffSeeWhoIsOnCallNowAndNext() {
        ZonedDateTime now = ZonedDateTime.now(TOKYO).truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime firstHandoff = now.minusHours(36).toLocalDateTime();
        ZonedDateTime overrideStart = now.plusHours(1);
        Map<String, Object> rotation = Map.of(
                "firstHandoff",
                firstHandoff.toString(),
                "shiftDays",
                1,
                "memberIds",
                List.of(agentId, adminId),
                "overrides",
                List.of(Map.of(
                        "userId",
                        agentId,
                        "startsAt",
                        overrideStart.toLocalDateTime().toString(),
                        "endsAt",
                        overrideStart.plusHours(2).toLocalDateTime().toString())));

        MvcTestResult saved = put(path, rotation, admin);

        assertThat(saved).hasStatusOk();
        assertThat(read(saved, "$.zone")).isEqualTo("Asia/Tokyo");
        assertThat(readAll(saved, "$.rotation.members[*].displayName")).containsExactly("当番 担当者", "当番 管理者");
        assertThat(read(saved, "$.rotation.firstHandoff")).startsWith(firstHandoff.toString());
        assertThat(JsonPath.<Integer>read(body(saved), "$.rotation.shiftDays")).isEqualTo(1);
        assertThat(read(saved, "$.rotation.overrides[0].user.displayName")).isEqualTo("当番 担当者");
        assertThat(read(saved, "$.rotation.overrides[0].startsAt"))
                .startsWith(overrideStart.toLocalDateTime().toString());
        MvcTestResult seen = get(path, agent);
        assertThat(seen).hasStatusOk();
        assertThat(readAll(seen, "$.timeline[*].user.displayName")).startsWith("当番 管理者", "当番 担当者", "当番 管理者", "当番 担当者");
        assertThat(JsonPath.<List<Boolean>>read(body(seen), "$.timeline[0:3].override"))
                .containsExactly(false, true, false);
        assertThat(JsonPath.<String>read(body(seen), "$.timeline[1].startsAt"))
                .isEqualTo(overrideStart.toInstant().toString());
        assertThat(get(path, customer)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(path, rotation, agent)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void aSupportDeskWithoutARotationHasNobodyOnCall() {
        MvcTestResult schedule = get(path, agent);

        assertThat(schedule).hasStatusOk();
        assertThat(JsonPath.<Object>read(body(schedule), "$.rotation")).isNull();
        assertThat(readAll(schedule, "$.timeline")).isEmpty();
        assertThat(get("/api/support-desks/NONE/on-call", agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(path, admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void onlyStaffWhoHandleTheSupportDeskCanBeOnCall() {
        handOnlyTo(supportDeskKey, List.of("oncall.admin@example.com"), admin);
        assertThat(put(path, rotation(List.of(agentId), 1), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(path, rotation(List.of(adminId), 1), admin)).hasStatusOk();
    }

    @Test
    void onlyStaffCanBeOnCall() {
        assertThat(put(path, rotation(List.of(agentId, customerId), 1), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(path, rotation(List.of(UUID.randomUUID().toString()), 1), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        path,
                        Map.of(
                                "firstHandoff",
                                "2026-11-30T09:00",
                                "shiftDays",
                                7,
                                "memberIds",
                                List.of(agentId),
                                "overrides",
                                List.of(Map.of(
                                        "userId",
                                        customerId,
                                        "startsAt",
                                        "2026-12-01T00:00",
                                        "endsAt",
                                        "2026-12-02T00:00"))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(path, rotation(List.of(agentId), 0), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(JsonPath.<Object>read(body(get(path, agent)), "$.rotation")).isNull();
    }

    @Test
    void changesAndRemovalAreAudited() {
        assertThat(put(path, rotation(List.of(agentId), 7), admin)).hasStatusOk();
        assertThat(put(path, rotation(List.of(agentId), 7), admin)).hasStatusOk();
        assertThat(put(path, rotation(List.of(agentId, adminId), 7), admin)).hasStatusOk();
        assertThat(delete(path, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete(path, agent)).hasStatus(HttpStatus.FORBIDDEN);

        assertThat(JsonPath.<Object>read(body(get(path, agent)), "$.rotation")).isNull();
        MvcTestResult log = get("/api/audit-log?area=SUPPORT_DESKS", admin);
        String mine = "$.entries[?(@.subject == '" + supportDeskKey + "')]";
        assertThat(JsonPath.<List<String>>read(body(log), mine + ".action"))
                .containsExactly("ON_CALL_DELETED", "ON_CALL_CHANGED", "ON_CALL_CHANGED", "SUPPORT_DESK_CREATED");
        assertThat(JsonPath.<List<Map<String, String>>>read(body(log), mine + ".changes[*]"))
                .containsExactly(
                        Map.of("field", "members", "before", "当番 担当者", "after", "当番 担当者、当番 管理者"),
                        Map.of("field", "members", "before", "", "after", "当番 担当者"),
                        Map.of("field", "firstHandoff", "before", "", "after", "2026-11-30T09:00"),
                        Map.of("field", "shiftDays", "before", "", "after", "7"),
                        Map.of("field", "overrides", "before", "", "after", "0"),
                        Map.of("field", "name", "before", "", "after", "当番"));
    }

    private static Map<String, Object> rotation(List<String> memberIds, int shiftDays) {
        return Map.of(
                "firstHandoff",
                "2026-11-30T09:00",
                "shiftDays",
                shiftDays,
                "memberIds",
                memberIds,
                "overrides",
                List.of());
    }
}
