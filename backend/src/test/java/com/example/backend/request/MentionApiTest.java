package com.example.backend.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class MentionApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private RequestPostProcessor admin;
    private String run = "";
    private String projectKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet() + "x" + System.nanoTime();
        admin = signedIn(email("admin"), "管理 太郎", "ADMIN");
        agent = signedIn(email("agent"), "担当 花子", "AGENT");
        alice = signedIn(email("alice"), "アリス", "CUSTOMER");
        projectKey = "MN" + RUNS.get();
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "メンション", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/projects/" + projectKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    void aMentionedAgentIsToldAndTheNoteKeepsWhoWasMentioned() {
        String key = submit();
        String adminId = idOf(email("admin"));

        MvcTestResult noted = comment(key, "@管理 太郎 見てください", true, List.of(adminId, adminId, idOf(email("agent"))));

        assertThat(noted).hasStatus(HttpStatus.CREATED);
        assertThat(readAll(noted, "$.change.mentioned[*].displayName")).containsExactly("担当 花子", "管理 太郎");
        assertThat(readAll(get("/api/requests/" + key + "/activity", agent), "$[-1].change.mentioned[*].id"))
                .containsExactly(idOf(email("agent")), adminId);
        List<ReceivedMail> received = mailpit.receivedBy(email("admin"));
        assertThat(received)
                .extracting(ReceivedMail::subject)
                .containsExactly("[" + key + "] 担当 花子 さんがメンションしました: 困っています");
        assertThat(received.getFirst().text()).contains("@管理 太郎 見てください").contains(DEFAULT_TENANT_URL + "queue/" + key);
        assertThat(mailpit.receivedBy(email("agent"))).isEmpty();
        assertThat(mailpit.receivedBy(email("alice")))
                .extracting(ReceivedMail::subject)
                .containsExactly("[" + key + "] 依頼を受け付けました: 困っています");
    }

    @Test
    void onlyStaffCanBeMentionedAndOnlyAFew() {
        String key = submit();

        assertThat(comment(key, "@アリス", false, List.of(idOf(email("alice"))))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(comment(key, "誰か", false, List.of("00000000-0000-0000-0000-000000000000")))
                .hasStatus(HttpStatus.BAD_REQUEST);
        List<String> many = java.util.stream.IntStream.rangeClosed(1, 21)
                .mapToObj(i -> idOf(signedInEmail("many" + i)))
                .toList();
        assertThat(comment(key, "全員", true, many)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(comment(key, "20 人", true, many.subList(0, 20))).hasStatus(HttpStatus.CREATED);
        assertThat(comment(key, "なし", true, Collections.emptyList())).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "省略", "internal", true), agent))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    void onlyStaffOfTheRequestsServiceAccountCanBeMentioned() {
        String key = submit();
        serviceAccountOnlyFor("メンションの拠点 " + run, List.of(signedInEmail("elsewhere")), admin);

        assertThat(comment(key, "@よそ", true, List.of(idOf(email("elsewhere"))))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mailpit.receivedBy(email("elsewhere"))).isEmpty();
    }

    private String signedInEmail(String name) {
        signedIn(email(name), name, "AGENT");
        return email(name);
    }

    private String email(String name) {
        return "mention." + name + "." + run + "@example.com";
    }

    private MvcTestResult comment(String key, String body, boolean internal, List<String> mentionIds) {
        return post(
                "/api/requests/" + key + "/comments",
                Map.of("body", body, "internal", internal, "mentionIds", mentionIds),
                agent);
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/projects/" + projectKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "困っています", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
