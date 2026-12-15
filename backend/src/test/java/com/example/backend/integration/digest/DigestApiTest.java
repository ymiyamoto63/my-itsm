package com.example.backend.integration.digest;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import com.example.backend.integration.digest.application.DigestClock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class DigestApiTest extends ApiTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");

    @Autowired
    private DigestClock digests;

    private RequestPostProcessor admin;
    private RequestPostProcessor me;
    private RequestPostProcessor alice;
    private String run = "";
    private String meEmail = "";
    private String mateEmail = "";
    private String teamAddress = "";
    private String itServiceKey = "";
    private String otherKey = "";
    private String otherTypeId = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        run = UUID.randomUUID().toString().substring(0, 8);
        admin = signedIn("digest.admin@example.com", "管理者", "ADMIN");
        meEmail = "digest." + run + ".me@example.com";
        mateEmail = "digest." + run + ".mate@example.com";
        teamAddress = "digest." + run + ".team@example.com";
        me = signedIn(meEmail, "まとめ 一郎", "AGENT");
        signedIn(mateEmail, "まとめ 二郎", "AGENT");
        alice = signedIn("digest.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = "MD" + run.substring(0, 4).toUpperCase(Locale.ROOT);
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "まとめ", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        handOnlyTo(itServiceKey, List.of(meEmail, mateEmail), admin);
        otherKey = "MX" + run.substring(0, 4).toUpperCase(Locale.ROOT);
        assertThat(post("/api/services", Map.of("key", otherKey, "name", "まとめの外", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        otherTypeId = read(
                post(
                        "/api/services/" + otherKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        assertThat(put(
                        calendarOf(itServiceKey),
                        Map.of("timeZone", "Asia/Tokyo", "workingHours", weekdays(), "holidays", List.of()),
                        admin))
                .hasStatusOk();
    }

    @Test
    @Requirement(
            id = "R63-1-1",
            value =
                    "スタッフが毎朝のまとめを受け取ると決めると、営業日の決めた時刻に、自分の担当とチームの未割り当ての未完了の依頼が 1 日 1 通のメールで届き、SLA の期限を過ぎたものと近いものが先頭に印付きで並ぶ")
    void aStaffMemberReceivesOneDigestOnAWorkingDayMorning() {
        String team = team(teamAddress);
        assertThat(put("/api/me/digest", setting("08:30", true, true, true), me))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"sendAt": "08:30:00", "assigned": true, "teamUnassigned": true, "sla": true}
                        """);
        moveTo(nextWorkingDay(), LocalTime.of(8, 40));
        String mine = submit("自分の依頼", meEmail);
        String unassigned = submit("チームの未割り当て", null);
        handTo(unassigned, team);
        String late = submit("期限切れの依頼", meEmail);
        String soon = submit("期限が近い依頼", meEmail);
        String done = submit("完了した依頼", meEmail);
        String others = submit("ほかの人の依頼", null);
        assertThat(put("/api/requests/" + others + "/assignee", Map.of("assigneeId", idOf(mateEmail)), admin))
                .hasStatusOk();
        assertThat(transition(done, "RESOLVED", admin)).hasStatusOk();
        String closed = read(
                post(
                        "/api/services/" + otherKey + "/requests",
                        Map.of(
                                "requestTypeId",
                                otherTypeId,
                                "summary",
                                "扱わなくなったサービス",
                                "details",
                                "",
                                "answers",
                                Map.of()),
                        alice),
                "$.key");
        assertThat(put("/api/requests/" + closed + "/assignee", Map.of("assigneeId", idOf(meEmail)), admin))
                .hasStatusOk();
        handOnlyTo(otherKey, List.of(mateEmail), admin);
        age(late, Duration.ofDays(30));
        age(soon, Duration.ofMinutes(210));

        digests.tick();
        digests.tick();

        List<ReceivedMail> mails = digestsTo(meEmail);
        assertThat(mails).hasSize(1);
        String text = mails.getFirst().text();
        assertThat(text).contains(mine, unassigned, late, soon).doesNotContain(done, others, closed);
        assertThat(text.split(late + " ", -1)).hasSize(2);
        assertThat(text.indexOf("[期限切れ] " + late)).isNotNegative().isLessThan(text.indexOf(mine));
        assertThat(text.indexOf("[期限間近] " + soon)).isNotNegative().isLessThan(text.indexOf(mine));
    }

    @Test
    @Requirement(id = "R69-0-403", value = "毎朝のまとめは、エージェントが扱わなくなったサービスの依頼を含めない")
    void aDigestLeavesOutTheRequestsOfServicesTheAgentNoLongerHandles() {
        assertThat(put("/api/me/digest", setting("08:30", true, false, false), me))
                .hasStatusOk();
        String own = submit("扱い続けるサービスの依頼", meEmail);
        String elsewhere = read(
                post(
                        "/api/services/" + otherKey + "/requests",
                        Map.of(
                                "requestTypeId",
                                otherTypeId,
                                "summary",
                                "手を離れるサービスの依頼",
                                "details",
                                "",
                                "answers",
                                Map.of()),
                        alice),
                "$.key");
        assertThat(put("/api/requests/" + elsewhere + "/assignee", Map.of("assigneeId", idOf(meEmail)), admin))
                .hasStatusOk();
        LocalDate handled = nextWorkingDay();
        moveTo(handled, LocalTime.of(8, 40));
        digests.tick();
        assertThat(digestOn(handled).text()).contains(own, elsewhere);

        handOnlyTo(otherKey, List.of(mateEmail), admin);
        LocalDate closed = nextWorkingDay();
        moveTo(closed, LocalTime.of(8, 40));
        digests.tick();

        assertThat(digestOn(closed).text()).contains(own).doesNotContain(elsewhere);
    }

    @Test
    @Requirement(id = "R63-1-2", value = "毎朝のまとめは、決めた時刻の前と、未完了の依頼が 0 件の日には送らない")
    void noDigestBeforeTheTimeOrWithoutOpenRequests() {
        assertThat(put("/api/me/digest", setting("09:00", true, true, false), me))
                .hasStatusOk();
        String noTeam = submit("どのチームでもない依頼", null);
        moveTo(nextWorkingDay(), LocalTime.of(8, 50));
        digests.tick();
        assertThat(digestsTo(meEmail)).isEmpty();

        time.advance(Duration.ofMinutes(20));
        digests.tick();
        assertThat(digestsTo(meEmail)).isEmpty();

        String target = submit("まとめの対象", meEmail);
        time.advance(Duration.ofDays(1));
        moveTo(nextWorkingDay(), LocalTime.of(9, 5));
        digests.tick();
        assertThat(digestsTo(meEmail))
                .singleElement()
                .extracting(ReceivedMail::text)
                .asString()
                .contains(target)
                .doesNotContain(noTeam, "SLA の期限を過ぎた・近い依頼");

        jdbc.sql("""
                        DELETE FROM department_members m USING users u, services s
                        WHERE u.id = m.user_id AND u.email = :email AND s.key = :key AND m.department_id <> s.department_id
                        """).param("email", meEmail).param("key", itServiceKey).update();
        LocalDate holiday = nextWorkingDay();
        assertThat(put(
                        calendarOf(itServiceKey),
                        Map.of(
                                "timeZone",
                                "Asia/Tokyo",
                                "workingHours",
                                weekdays(),
                                "holidays",
                                List.of(Map.of("date", holiday.toString(), "name", "部門の休み"))),
                        admin))
                .hasStatusOk();
        moveTo(holiday, LocalTime.of(9, 5));
        digests.tick();
        assertThat(digestsTo(meEmail)).hasSize(1);
    }

    @Test
    @Requirement(id = "R63-1-3", value = "毎朝のまとめはスタッフだけが自分で決め、時刻と、少なくとも 1 つの含めるものを選ぶ。止めると届かない")
    void onlyStaffChooseTheirOwnDigest() {
        assertThat(get("/api/me/digest", me))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.setting")
                .isNull();
        assertThat(put("/api/me/digest", setting("08:30", true, true, true), alice))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/me/digest", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/me/digest", setting("08:30", false, false, false), me))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/me/digest", setting("8:30", true, false, false), me))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/me/digest", setting("07:15", false, true, false), me))
                .hasStatusOk();
        assertThat(get("/api/me/digest", me)).bodyJson().isLenientlyEqualTo("""
                {"setting": {"sendAt": "07:15:00", "assigned": false, "teamUnassigned": true, "sla": false}}
                """);

        submit("止めたあとの依頼", meEmail);
        assertThat(delete("/api/me/digest", me)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get("/api/me/digest", me))
                .bodyJson()
                .extractingPath("$.setting")
                .isNull();
        moveTo(nextWorkingDay(), LocalTime.of(8, 0));
        digests.tick();
        assertThat(digestsTo(meEmail)).isEmpty();
    }

    @Test
    @Requirement(id = "R63-1-4", value = "チームにまとめの宛先を決めると、営業日の朝に、チームの未割り当ての依頼と、チームの依頼のうち SLA の期限を過ぎたものと近いものが届く")
    void aTeamAddressReceivesTheTeamsDigest() {
        assertThat(post(
                        teamsOf(itServiceKey),
                        Map.of(
                                "name",
                                "宛先が誤り",
                                "memberIds",
                                List.of(idOf(meEmail)),
                                "assignment",
                                "MANUAL",
                                "digestAddress",
                                "not-an-address"),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        String team = team("digest." + run + ".old@example.com");
        assertThat(put(
                        "/api/teams/" + team,
                        Map.of(
                                "name",
                                "まとめの班",
                                "memberIds",
                                List.of(idOf(meEmail)),
                                "assignment",
                                "MANUAL",
                                "digestAddress",
                                teamAddress),
                        admin))
                .hasStatusOk();
        assertThat(get(teamsOf(itServiceKey), admin))
                .bodyJson()
                .extractingPath("$[?(@.id == '" + team + "')].digestAddress")
                .asArray()
                .containsExactly(teamAddress);
        assertThat(get("/api/audit-log?area=USERS", admin))
                .bodyJson()
                .extractingPath("$.entries[?(@.action == 'TEAM_CHANGED')].changes[?(@.field == 'digestAddress')]")
                .asArray()
                .contains(Map.of(
                        "field",
                        "digestAddress",
                        "before",
                        "digest." + run + ".old@example.com",
                        "after",
                        teamAddress));
        moveTo(nextWorkingDay(), LocalTime.of(8, 40));
        String unassigned = submit("チームの未割り当て", null);
        handTo(unassigned, team);
        String late = submit("チームの期限切れ", null);
        handTo(late, team);
        assertThat(put("/api/requests/" + late + "/assignee", Map.of("assigneeId", idOf(mateEmail)), admin))
                .hasStatusOk();
        age(late, Duration.ofDays(30));
        String calm = submit("チームの担当済み", null);
        handTo(calm, team);
        assertThat(put("/api/requests/" + calm + "/assignee", Map.of("assigneeId", idOf(mateEmail)), admin))
                .hasStatusOk();
        String outside = submit("チームの外", null);

        digests.tick();
        digests.tick();
        digests.tick();

        List<ReceivedMail> mails = digestsTo(teamAddress);
        assertThat(mails).hasSize(1);
        assertThat(mails.getFirst().text())
                .contains(unassigned, "[期限切れ] " + late)
                .doesNotContain(calm, outside);
    }

    private static List<Map<String, String>> weekdays() {
        return Arrays.stream(DayOfWeek.values())
                .filter(day -> day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY)
                .map(day -> Map.of("day", day.name(), "start", "00:00", "end", "23:59:59"))
                .toList();
    }

    private List<ReceivedMail> digestsTo(String email) {
        return mailpit.receivedBy(email).stream()
                .filter(mail -> mail.subject().startsWith("[未完了の依頼のまとめ]"))
                .toList();
    }

    private ReceivedMail digestOn(LocalDate day) {
        String subject = "[未完了の依頼のまとめ] " + day.getMonthValue() + " 月 " + day.getDayOfMonth() + " 日";
        List<ReceivedMail> sent = digestsTo(meEmail).stream()
                .filter(mail -> mail.subject().equals(subject))
                .toList();
        assertThat(sent).hasSize(1);
        return sent.getFirst();
    }

    private Map<String, Object> setting(String sendAt, boolean assigned, boolean teamUnassigned, boolean sla) {
        return Map.of("sendAt", sendAt, "assigned", assigned, "teamUnassigned", teamUnassigned, "sla", sla);
    }

    private String team(String address) {
        return read(
                post(
                        teamsOf(itServiceKey),
                        Map.of(
                                "name",
                                "まとめの班",
                                "memberIds",
                                List.of(idOf(meEmail)),
                                "assignment",
                                "MANUAL",
                                "digestAddress",
                                address),
                        admin),
                "$.id");
    }

    private String submit(String summary, @Nullable String assigneeEmail) {
        String key = read(
                post(
                        "/api/services/" + itServiceKey + "/requests",
                        Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                        alice),
                "$.key");
        if (assigneeEmail != null) {
            assertThat(put("/api/requests/" + key + "/assignee", Map.of("assigneeId", idOf(assigneeEmail)), admin))
                    .hasStatusOk();
        }
        age(key, Duration.ofMinutes(1));
        return key;
    }

    private void handTo(String key, String team) {
        assertThat(put("/api/requests/" + key + "/team", Map.of("teamId", team), admin))
                .hasStatusOk();
    }

    private void age(String key, Duration age) {
        jdbc.sql("""
                        UPDATE service_requests r SET created_at = :at
                        FROM services p
                        WHERE p.id = r.service_id AND p.key || '-' || r.number = :key
                        """)
                .param("at", java.sql.Timestamp.from(time.instant().minus(age)))
                .param("key", key)
                .update();
    }

    private LocalDate nextWorkingDay() {
        LocalDate day = LocalDate.now(time.withZone(TOKYO)).plusDays(1);
        while (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY) {
            day = day.plusDays(1);
        }
        return day;
    }

    private void moveTo(LocalDate day, LocalTime at) {
        Instant target = day.atTime(at).atZone(TOKYO).toInstant();
        time.advance(Duration.between(time.instant(), target));
    }
}
