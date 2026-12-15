package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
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
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("participant.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("participant.agent@example.com", "担当者", "AGENT");
        alice = signedIn("participant.alice@example.com", "アリス", "CUSTOMER");
        bob = signedIn("participant.bob@example.com", "ボブ", "CUSTOMER");
        carol = signedIn("participant.carol@example.com", "キャロル", "CUSTOMER");
        signedIn("participant.dave@example.com", "デイブ", "CUSTOMER");
        signedIn("participant.erin@example.com", "エリン", "CUSTOMER");
        inOneCompany(
                "participant.alice@example.com",
                "participant.bob@example.com",
                "participant.carol@example.com",
                "participant.dave@example.com");
        bobId = idOf("participant.bob@example.com");
        itServiceKey = "PT" + KEYS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "参加者", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-27", value = "報告者とスタッフは参加者を足し外しでき、参加者は依頼を見て返信できるが解決はできず、自分で抜けられる")
    void aParticipantSeesTheRequestAndRepliesToIt() {
        String key = submit();

        assertThat(readAll(add(key, "participant.bob@example.com", alice), "$[*].name"))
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
    @Requirement(id = "R69-0-27")
    void theReporterAndStaffChooseTheParticipants() {
        String key = submit();
        add(key, "participant.bob@example.com", alice);

        assertThat(add(key, "participant.dave@example.com", bob)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(add(key, "participant.dave@example.com", carol)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(add(key, "participant.dave@example.com", agent), "$[*].name"))
                .containsExactly("ボブ", "デイブ");
        assertThat(readAll(add(key, "participant.bob@example.com", alice), "$[*].name"))
                .containsExactly("ボブ", "デイブ");
        assertThat(add(key, "participant.agent@example.com", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "participant.alice@example.com", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "nobody@elsewhere.test", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "not an address", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/requests/" + key + "/participants", Map.of(), alice))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-27")
    void participantsAreRemovedByTheReporterStaffOrThemselves() {
        String key = submit();
        add(key, "participant.bob@example.com", alice);
        add(key, "participant.dave@example.com", alice);
        String daveId = idOf("participant.dave@example.com");

        assertThat(remove(key, daveId, bob)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(readAll(remove(key, daveId, agent), "$[*].name")).containsExactly("ボブ");
        assertThat(remove(key, daveId, alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(remove(key, bobId, bob), "$[*]")).isEmpty();
        assertThat(get("/api/requests/" + key, bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get("/api/requests/" + key, alice), "$.participants"))
                .isEmpty();
        add(key, "participant.bob@example.com", alice);
        assertThat(readAll(remove(key, bobId, alice), "$[*]")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-28", value = "参加者はサービスが扱うお客様から、1 つの依頼に 20 人まで加えられる")
    void aRequestHasAtMostTwentyParticipants() {
        String key = submit();
        IntStream.range(0, 20).forEach(index -> {
            String email =
                    "participant" + itServiceKey.toLowerCase(java.util.Locale.ROOT) + "." + index + "@example.com";
            signedIn(email, "参加者 " + index, "CUSTOMER");
            inOneCompany("participant.alice@example.com", email);
            assertThat(add(key, email, agent)).hasStatusOk();
        });
        String extra = "participant" + itServiceKey.toLowerCase(java.util.Locale.ROOT) + ".extra@example.com";
        signedIn(extra, "21 人目", "CUSTOMER");
        inOneCompany("participant.alice@example.com", extra);

        assertThat(add(key, extra, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "participant" + itServiceKey.toLowerCase(java.util.Locale.ROOT) + ".0@example.com", agent))
                .hasStatusOk();
    }

    @Test
    void onlyPeopleOfTheReportersCompanyTakePart() {
        String key = submit();
        signedIn("participant.frank@example.com", "フランク", "CUSTOMER");
        inOneCompany("participant.erin@example.com", "participant.frank@example.com");

        assertThat(add(key, "participant.erin@example.com", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "participant.erin@example.com", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "participant.erin@example.com", admin)).hasStatus(HttpStatus.BAD_REQUEST);
        inOneCompany("participant.alice@example.com", "participant.erin@example.com");
        assertThat(readAll(add(key, "participant.erin@example.com", alice), "$[*].name"))
                .containsExactly("エリン");
    }

    @Test
    @Requirement(id = "I10")
    void aParticipantWhoLeavesTheReportersCompanyNoLongerSeesTheRequest() {
        String graceEmail = "participant.grace" + KEYS.get() + "@example.com";
        RequestPostProcessor grace = signedIn(graceEmail, "グレース", "CUSTOMER");
        inOneCompany("participant.alice@example.com", graceEmail);
        String key = submit();
        assertThat(add(key, graceEmail, alice)).hasStatusOk();
        assertThat(get("/api/requests/" + key, grace)).hasStatusOk();

        jdbc.sql("DELETE FROM organization_members WHERE user_id = (SELECT id FROM users WHERE email = :email)")
                .param("email", graceEmail)
                .update();
        inOneCompany(graceEmail, "participant.erin@example.com");
        int mailsBefore = mailpit.receivedBy(graceEmail).size();
        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "確認します", "internal", false), agent))
                .hasStatus(HttpStatus.CREATED);

        assertThat(get("/api/requests/" + key, grace)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get("/api/requests/mine", grace), "$[*].key")).doesNotContain(key);
        assertThat(post("/api/requests/" + key + "/replies", Map.of("body", "まだ見えますか"), grace))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get("/api/requests/" + key, agent), "$.participants[*].displayName"))
                .doesNotContain("グレース");
        assertThat(mailpit.receivedBy(graceEmail)).hasSize(mailsBefore);
    }

    @Test
    void customersOutsideEveryCompanyTakeNoPart() {
        String key = submit();
        signedIn("participant.loner@example.com", "ひとり", "CUSTOMER");

        assertThat(add(key, "participant.loner@example.com", agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-28")
    void onlyCustomersTheItServiceServesTakePart() {
        openPortalOnlyTo(
                itServiceKey,
                List.of("participant.alice@example.com", "participant.bob@example.com"),
                List.of(),
                admin);
        String key = submit();

        assertThat(add(key, "participant.dave@example.com", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(add(key, "participant.dave@example.com", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(add(key, "participant.bob@example.com", agent), "$[*].name"))
                .containsExactly("ボブ");
    }

    @Test
    @Requirement(id = "R58-2-1", value = "報告者とスタッフは、報告者と同じ顧客企業のドメインのアドレスを、依頼のメールだけの関係者に足し外しできる")
    void theReporterAndStaffCopyARequestToAddressesOfTheReportersCompany() {
        String key = submit();
        String copy = "copy." + itServiceKey.toLowerCase(java.util.Locale.ROOT) + "@example.com";
        String uri = "/api/requests/" + key + "/participants";

        assertThat(readAll(
                        post(uri, Map.of("email", copy.toUpperCase(java.util.Locale.ROOT)), alice),
                        "$[?(@.account == false)].name"))
                .containsExactly(copy);
        assertThat(readAll(post(uri, Map.of("email", copy), agent), "$[?(@.account == false)].name"))
                .containsExactly(copy);
        assertThat(post(uri, Map.of("email", "someone@elsewhere.test"), alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(uri, Map.of("email", "not an address"), alice)).hasStatus(HttpStatus.BAD_REQUEST);
        add(key, "participant.bob@example.com", alice);
        assertThat(post(uri, Map.of("email", "other@example.com"), bob)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(uri, Map.of("email", "other@example.com"), carol)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(uri, bob), "$[?(@.account == false)].name")).containsExactly(copy);
        assertThat(get(uri, carol)).hasStatus(HttpStatus.NOT_FOUND);

        String second = "second." + copy;
        assertThat(post(uri, Map.of("email", second), alice)).hasStatusOk();
        assertThat(delete(uri + "/emails/" + copy, bob)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(readAll(delete(uri + "/emails/" + copy, alice), "$[?(@.account == false)].name"))
                .containsExactly(second);
        assertThat(delete(uri + "/emails/" + copy, agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void theDomainOfAStaffMemberInTheReportersCompanyIsNotTheCompanys() {
        signedIn("participant.staff@staff.test", "社内の担当者", "AGENT");
        inOneCompany("participant.alice@example.com", "participant.staff@staff.test");
        String uri = "/api/requests/" + submit() + "/participants";

        assertThat(post(uri, Map.of("email", "someone@staff.test"), alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(uri, Map.of("email", "someone@example.com"), alice)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R58-2-2", value = "依頼のメールだけの関係者は 20 件まで")
    void aRequestIsCopiedToAtMostTwentyAddresses() {
        String key = submit();
        String uri = "/api/requests/" + key + "/participants";
        IntStream.range(0, 20)
                .forEach(index -> assertThat(post(uri, Map.of("email", "copy" + index + "@example.com"), agent))
                        .hasStatusOk());

        assertThat(post(uri, Map.of("email", "copy20@example.com"), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(uri, Map.of("email", "copy0@example.com"), agent)).hasStatusOk();
    }

    private MvcTestResult add(String key, String email, RequestPostProcessor as) {
        return post("/api/requests/" + key + "/participants", Map.of("email", email), as);
    }

    private MvcTestResult remove(String key, String userId, RequestPostProcessor as) {
        return delete("/api/requests/" + key + "/participants/" + userId, as);
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "共有のプリンター", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
