package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ParticipantApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private RequestPostProcessor bob;
    private RequestPostProcessor carol;
    private String bobId = "";
    private String supportDeskKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("participant.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("participant.agent@example.com", "担当者", "AGENT");
        alice = signedIn("participant.alice@example.com", "アリス", "CUSTOMER");
        bob = signedIn("participant.bob@example.com", "ボブ", "CUSTOMER");
        carol = signedIn("participant.carol@example.com", "キャロル", "CUSTOMER");
        signedIn("participant.dave@example.com", "デイブ", "CUSTOMER");
        bobId = idOf("participant.bob@example.com");
        supportDeskKey = "PT" + KEYS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "参加者", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    void aParticipantSeesTheRequestAndRepliesToIt() {
        String key = submit();

        assertThat(readAll(add(key, "participant.bob@example.com", alice), "$[*].displayName"))
                .containsExactly("ボブ");
        assertThat(readAll(get("/api/requests/" + key, alice), "$.participants[*].displayName"))
                .containsExactly("ボブ");
        assertThat(get("/api/requests/" + key, bob)).hasStatusOk();
        assertThat(readAll(get("/api/requests/" + key, bob), "$.reporterActions"))
                .containsExactly("REPLY");
        assertThat(readAll(get("/api/requests/mine", bob), "$[*].key")).contains(key);
        assertThat(post("/api/requests/" + key + "/replies", Map.of("body", "私も困っています"), bob))
                .hasStatus(HttpStatus.CREATED);
        assertThat(get("/api/requests/" + key, carol)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get("/api/requests/mine", carol), "$[*].key")).doesNotContain(key);
    }

    @Test
    void theReporterAndStaffChooseTheParticipants() {
        String key = submit();
        add(key, "participant.bob@example.com", alice);

        assertThat(add(key, "participant.dave@example.com", bob)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(add(key, "participant.dave@example.com", carol)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(add(key, "participant.dave@example.com", agent), "$[*].displayName"))
                .containsExactly("ボブ", "デイブ");
        assertThat(readAll(add(key, "participant.bob@example.com", alice), "$[*].displayName"))
                .containsExactly("ボブ", "デイブ");
        assertThat(add(key, "participant.agent@example.com", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "participant.alice@example.com", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "nobody@example.com", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "not an address", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/requests/" + key + "/participants", Map.of(), alice))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void participantsAreRemovedByTheReporterStaffOrThemselves() {
        String key = submit();
        add(key, "participant.bob@example.com", alice);
        add(key, "participant.dave@example.com", alice);
        String daveId = idOf("participant.dave@example.com");

        assertThat(remove(key, daveId, bob)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(readAll(remove(key, daveId, agent), "$[*].displayName")).containsExactly("ボブ");
        assertThat(remove(key, daveId, alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(remove(key, bobId, bob), "$[*]")).isEmpty();
        assertThat(get("/api/requests/" + key, bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get("/api/requests/" + key, alice), "$.participants"))
                .isEmpty();
        add(key, "participant.bob@example.com", alice);
        assertThat(readAll(remove(key, bobId, alice), "$[*]")).isEmpty();
    }

    @Test
    void aRequestHasAtMostTwentyParticipants() {
        String key = submit();
        IntStream.range(0, 20).forEach(index -> {
            String email =
                    "participant" + supportDeskKey.toLowerCase(java.util.Locale.ROOT) + "." + index + "@example.com";
            signedIn(email, "参加者 " + index, "CUSTOMER");
            assertThat(add(key, email, agent)).hasStatusOk();
        });
        String extra = "participant" + supportDeskKey.toLowerCase(java.util.Locale.ROOT) + ".extra@example.com";
        signedIn(extra, "21 人目", "CUSTOMER");

        assertThat(add(key, extra, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(
                        key,
                        "participant" + supportDeskKey.toLowerCase(java.util.Locale.ROOT) + ".0@example.com",
                        agent))
                .hasStatusOk();
    }

    @Test
    void onlyCustomersTheSupportDeskServesTakePart() {
        openPortalOnlyTo(
                supportDeskKey,
                List.of("participant.alice@example.com", "participant.bob@example.com"),
                List.of(),
                admin);
        String key = submit();

        assertThat(add(key, "participant.dave@example.com", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "participant.dave@example.com", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(add(key, "participant.bob@example.com", agent), "$[*].displayName"))
                .containsExactly("ボブ");
    }

    private MvcTestResult add(String key, String email, RequestPostProcessor as) {
        return post("/api/requests/" + key + "/participants", Map.of("email", email), as);
    }

    private MvcTestResult remove(String key, String userId, RequestPostProcessor as) {
        return delete("/api/requests/" + key + "/participants/" + userId, as);
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/support-desks/" + supportDeskKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "共有のプリンター", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
