package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class MyRequestsApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private RequestPostProcessor bob;
    private String itServiceKey = "";
    private String typeId = "";
    private String organizationId = "";
    private String printer = "";
    private String mail = "";
    private String jam = "";
    private String vpn = "";

    @BeforeEach
    void setUp() {
        int n = RUNS.incrementAndGet();
        String run = n + "x" + System.nanoTime();
        admin = signedIn("mine.admin." + run + "@example.com", "管理者", "ADMIN");
        agent = signedIn("mine.agent." + run + "@example.com", "担当者", "AGENT");
        alice = signedIn("mine.alice." + run + "@example.com", "アリス", "CUSTOMER");
        bob = signedIn("mine.bob." + run + "@example.com", "ボブ", "CUSTOMER");
        itServiceKey = "MR" + n;
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "自分の依頼", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        organizationId = read(post("/api/organizations", Map.of("name", "総務部 " + run), admin), "$.id");
        for (String email : List.of("mine.alice." + run + "@example.com", "mine.bob." + run + "@example.com")) {
            assertThat(post("/api/organizations/" + organizationId + "/members", Map.of("email", email), admin))
                    .hasStatus(HttpStatus.CREATED);
        }
        printer = submit("プリンターが動かない", organizationId, alice);
        mail = submit("メールが届かない", null, alice);
        jam = submit("プリンターの紙詰まり", organizationId, alice);
        vpn = submit("VPN につながらない", null, bob);
        time.advance(Duration.ofMinutes(1));
        assertThat(transition(jam, "RESOLVED", agent)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R68-3-2", value = "お客様の依頼の一覧は、見方・共有先・状態・言葉で絞った依頼と、それぞれの件数をサーバーで返す")
    void aCustomerListsTheirRequestsByViewProgressAndWordsWithTheCounts() {
        MvcTestResult organization = myRequests("view=ORGANIZATION", bob);
        assertThat(keys(organization)).containsExactly(jam, printer);
        assertThat(organization)
                .bodyJson()
                .extractingPath("$.counts")
                .isEqualTo(Map.of(
                        "mine", 1,
                        "organization", 2,
                        "all", 2,
                        "open", 1,
                        "done", 1,
                        "groups", List.of(Map.of("id", organizationId, "requests", 2))));

        assertThat(keys(myRequests("view=ORGANIZATION&progress=OPEN", bob))).containsExactly(printer);
        assertThat(keys(myRequests("view=ORGANIZATION&progress=DONE", bob))).containsExactly(jam);

        MvcTestResult jammed = myRequests("view=ORGANIZATION&text=" + "紙詰まり", bob);
        assertThat(keys(jammed)).containsExactly(jam);
        assertThat(jammed).bodyJson().extractingPath("$.counts.all").isEqualTo(1);
        assertThat(jammed).bodyJson().extractingPath("$.counts.open").isEqualTo(0);
        assertThat(jammed).bodyJson().extractingPath("$.counts.organization").isEqualTo(2);

        assertThat(keys(myRequests("view=ORGANIZATION&text=アリス " + itServiceKey.toLowerCase(Locale.ROOT), bob)))
                .containsExactly(jam, printer);
        assertThat(keys(myRequests("view=ORGANIZATION&text=相談 動かない", bob))).containsExactly(printer);
        assertThat(keys(myRequests("", bob))).containsExactly(vpn);
        assertThat(keys(myRequests("text=ＶＰＮ", bob))).containsExactly(vpn);
        assertThat(keys(myRequests("view=MINE", alice))).containsExactly(jam, mail, printer);
    }

    @Test
    @Requirement(id = "R68-3-2")
    void aCustomerNarrowsTheOrganizationViewToOneGroup() {
        String other = UUID.randomUUID().toString();

        MvcTestResult none = myRequests("view=ORGANIZATION&group=" + other, bob);
        assertThat(keys(none)).isEmpty();
        assertThat(none).bodyJson().extractingPath("$.counts.all").isEqualTo(0);
        assertThat(none).bodyJson().extractingPath("$.counts.organization").isEqualTo(2);
        assertThat(keys(myRequests("view=ORGANIZATION&group=" + organizationId, bob)))
                .containsExactly(jam, printer);
        assertThat(keys(myRequests("view=MINE&group=" + other, alice))).containsExactly(jam, mail, printer);
    }

    @Test
    @Requirement(id = "R68-3-2")
    void theListReturnsTheNewestRequestsUpToTheLimitAndCountsTheRest() {
        MvcTestResult newest = myRequests("view=MINE&limit=2", alice);

        assertThat(keys(newest)).containsExactly(jam, mail);
        assertThat(newest).bodyJson().extractingPath("$.counts.all").isEqualTo(3);
        assertThat(myRequests("limit=0", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(myRequests("limit=101", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(myRequests("view=EVERYONE", alice)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private String submit(String summary, @Nullable String sharedWith, RequestPostProcessor as) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("requestTypeId", typeId);
        body.put("summary", summary);
        body.put("details", "");
        body.put("answers", Map.of());
        body.put("sharedWith", sharedWith);
        time.advance(Duration.ofMinutes(1));
        MvcTestResult created = post("/api/services/" + itServiceKey + "/requests", body, as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private MvcTestResult myRequests(String query, RequestPostProcessor as) {
        return get("/api/my-requests" + (query.isEmpty() ? "" : "?" + query), as);
    }

    private static List<String> keys(MvcTestResult result) {
        assertThat(result).hasStatusOk();
        return readAll(result, "$.requests[*].key");
    }
}
