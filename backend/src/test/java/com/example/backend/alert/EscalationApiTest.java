package com.example.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.alert.application.EscalationClock;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class EscalationApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    @Autowired
    private EscalationClock clock;

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private String adminEmail = "";
    private String firstEmail = "";
    private String secondEmail = "";
    private String backupEmail = "";
    private String backupId = "";
    private String customerId = "";
    private String projectKey = "";
    private String url = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        adminEmail = "escalation" + run + ".admin@example.com";
        admin = signedIn(adminEmail, "エスカレーション 管理者", "ADMIN");
        firstEmail = "escalation" + run + ".first@example.com";
        agent = signedIn(firstEmail, "一番手", "AGENT");
        secondEmail = "escalation" + run + ".second@example.com";
        signedIn(secondEmail, "二番手", "AGENT");
        backupEmail = "escalation" + run + ".backup@example.com";
        signedIn(backupEmail, "控え", "AGENT");
        backupId = idOf(backupEmail);
        signedIn("escalation.customer@example.com", "お客様", "CUSTOMER");
        customerId = idOf("escalation.customer@example.com");
        projectKey = "ES" + run;
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "監視", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        url = read(
                post(
                        projectUri("/alert-integrations"),
                        Map.of(
                                "name",
                                "監視",
                                "serviceAccountId",
                                defaultServiceAccount().value().toString()),
                        admin),
                "$.url");
        assertThat(put(
                        projectUri("/on-call"),
                        Map.of(
                                "firstHandoff",
                                "2020-01-01T09:00",
                                "shiftDays",
                                1,
                                "memberIds",
                                List.of(idOf(firstEmail), idOf(secondEmail)),
                                "overrides",
                                List.of()),
                        admin))
                .hasStatusOk();
    }

    @Test
    void anUnacknowledgedAlertIsEscalatedStepByStep() {
        assertThat(put(
                        projectUri("/escalation"),
                        steps(step(5, "NEXT_ON_CALL", null), step(10, "USER", backupId), step(30, "ADMINS", null)),
                        admin))
                .hasStatusOk();
        String nextOnCall = read(get(projectUri("/on-call"), agent), "$.timeline[1].user.displayName");
        String nextEmail = nextOnCall.equals("一番手") ? firstEmail : secondEmail;
        String id = raise("ディスクがいっぱい");

        clock.tick();
        assertThat(escalationsOf(id)).isZero();

        age(id, 12);
        clock.tick();
        clock.tick();

        assertThat(escalationsOf(id)).isEqualTo(2);
        assertThat(subjectsTo(nextEmail)).containsOnlyOnce("[" + projectKey + "] 確認されていないアラート: ディスクがいっぱい");
        List<ReceivedMail> backup = mailpit.receivedBy(backupEmail);
        assertThat(backup).hasSize(1);
        assertThat(backup.getFirst().text()).contains("10 分", DEFAULT_TENANT_URL + "alerts/" + id);
        assertThat(subjectsTo(adminEmail)).noneMatch(subject -> subject.contains("確認されていない"));

        age(id, 31);
        clock.tick();

        assertThat(escalationsOf(id)).isEqualTo(3);
        assertThat(subjectsTo(adminEmail)).containsOnlyOnce("[" + projectKey + "] 確認されていないアラート: ディスクがいっぱい");
    }

    @Test
    void withASingleMemberTheNextOnCallIsThatSamePerson() {
        assertThat(put(
                        projectUri("/on-call"),
                        Map.of(
                                "firstHandoff",
                                "2020-01-01T09:00",
                                "shiftDays",
                                7,
                                "memberIds",
                                List.of(idOf(secondEmail)),
                                "overrides",
                                List.of()),
                        admin))
                .hasStatusOk();
        assertThat(put(projectUri("/escalation"), steps(step(1, "NEXT_ON_CALL", null)), admin))
                .hasStatusOk();
        String id = raise("ひとりの当番");
        age(id, 2);

        clock.tick();

        assertThat(subjectsTo(secondEmail)).contains("[" + projectKey + "] 確認されていないアラート: ひとりの当番");
    }

    @Test
    void acknowledgedAndClosedAlertsAreNotEscalated() {
        assertThat(put(projectUri("/escalation"), steps(step(1, "USER", backupId)), admin))
                .hasStatusOk();
        String acknowledged = raise("確認済み");
        String closed = raise("クローズ済み");
        assertThat(post("/api/alerts/" + acknowledged + "/acknowledge", Map.of(), agent))
                .hasStatusOk();
        assertThat(post("/api/alerts/" + closed + "/close", Map.of(), agent)).hasStatusOk();
        age(acknowledged, 5);
        age(closed, 5);

        clock.tick();

        assertThat(escalationsOf(acknowledged)).isZero();
        assertThat(escalationsOf(closed)).isZero();
        assertThat(mailpit.receivedBy(backupEmail)).isEmpty();
    }

    @Test
    void aDeactivatedPersonIsSkipped() {
        assertThat(put(projectUri("/escalation"), steps(step(1, "USER", backupId)), admin))
                .hasStatusOk();
        jdbc.sql("UPDATE users SET deactivated_at = now() WHERE email = :email")
                .param("email", backupEmail)
                .update();
        String id = raise("止められた人");
        age(id, 2);

        clock.tick();

        assertThat(escalationsOf(id)).isEqualTo(1);
        assertThat(mailpit.receivedBy(backupEmail)).isEmpty();
    }

    @Test
    void adminsDecideTheStepsAndChangesAreAudited() {
        assertThat(JsonPath.<List<Object>>read(body(get(projectUri("/escalation"), agent)), "$.steps"))
                .isEmpty();
        Map<String, Object> policy = steps(step(5, "NEXT_ON_CALL", null), step(15, "USER", backupId));

        MvcTestResult saved = put(projectUri("/escalation"), policy, admin);

        assertThat(saved).hasStatusOk();
        assertThat(readAll(saved, "$.steps[*].target")).containsExactly("NEXT_ON_CALL", "USER");
        assertThat(read(saved, "$.steps[1].user.displayName")).isEqualTo("控え");
        assertThat(readAll(get(projectUri("/escalation"), agent), "$.steps[*].target"))
                .containsExactly("NEXT_ON_CALL", "USER");
        assertThat(put(projectUri("/escalation"), policy, admin)).hasStatusOk();
        assertThat(put(projectUri("/escalation"), policy, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(projectUri("/escalation"), steps(step(5, "ADMINS", null), step(5, "ADMINS", null)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(projectUri("/escalation"), steps(step(5, "USER", null)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(projectUri("/escalation"), steps(step(5, "USER", customerId)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(projectUri("/escalation"), steps(step(0, "ADMINS", null)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        projectUri("/escalation"),
                        steps(
                                step(1, "ADMINS", null),
                                step(2, "ADMINS", null),
                                step(3, "ADMINS", null),
                                step(4, "ADMINS", null),
                                step(5, "ADMINS", null),
                                step(6, "ADMINS", null)),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/projects/NONE/escalation", agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(projectUri("/escalation"), steps(), admin)).hasStatusOk();

        MvcTestResult log = get("/api/audit-log?area=PROJECTS", admin);
        String mine = "$.entries[?(@.subject == '" + projectKey + "' && @.action == 'ESCALATION_CHANGED')]";
        assertThat(JsonPath.<List<Map<String, String>>>read(body(log), mine + ".changes[*]"))
                .containsExactly(
                        Map.of("field", "steps", "before", "5 分後: 次の当番、15 分後: 控え", "after", ""),
                        Map.of("field", "steps", "before", "", "after", "5 分後: 次の当番、15 分後: 控え"));
    }

    private String raise(String summary) {
        MvcTestResult raised = mvc.post()
                .uri(URI.create(url).getPath())
                .with(anonymous())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("summary", summary)))
                .exchange();
        assertThat(raised).hasStatus(HttpStatus.CREATED);
        return read(raised, "$.alert");
    }

    private void age(String id, int minutes) {
        jdbc.sql("UPDATE alerts SET created_at = now() - make_interval(mins => :minutes) WHERE id = :id::uuid")
                .param("minutes", minutes)
                .param("id", id)
                .update();
    }

    private int escalationsOf(String id) {
        return JsonPath.<Integer>read(body(get("/api/alerts/" + id, agent)), "$.escalations");
    }

    private List<String> subjectsTo(String email) {
        return mailpit.receivedBy(email).stream().map(ReceivedMail::subject).toList();
    }

    private String projectUri(String suffix) {
        return "/api/projects/" + projectKey + suffix;
    }

    private static Map<String, Object> steps(Object... steps) {
        return Map.of("steps", List.of(steps));
    }

    private static Map<String, Object> step(int afterMinutes, String target, @Nullable String userId) {
        Map<String, Object> step = new HashMap<>();
        step.put("afterMinutes", afterMinutes);
        step.put("target", target);
        step.put("userId", userId);
        return step;
    }
}
