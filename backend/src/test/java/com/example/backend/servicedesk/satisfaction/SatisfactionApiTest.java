package com.example.backend.servicedesk.satisfaction;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class SatisfactionApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private RequestPostProcessor bob;
    private RequestPostProcessor carol;
    private String itServiceKey = "";
    private String typeId = "";
    private String organizationId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("csat.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("csat.agent@example.com", "担当者", "AGENT");
        alice = signedIn("csat.alice@example.com", "アリス", "CUSTOMER");
        bob = signedIn("csat.bob@example.com", "ボブ", "CUSTOMER");
        carol = signedIn("csat.carol@example.com", "キャロル", "CUSTOMER");
        int run = KEYS.incrementAndGet();
        itServiceKey = "CS" + run;
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "満足度", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        organizationId = read(post("/api/organizations", Map.of("name", "満足度の部署 " + run), admin), "$.id");
        for (String email : List.of("csat.alice@example.com", "csat.bob@example.com")) {
            assertThat(post("/api/organizations/" + organizationId + "/members", Map.of("email", email), admin))
                    .hasStatus(HttpStatus.CREATED);
        }
    }

    @Test
    @Requirement(id = "R69-0-92", value = "報告者は解決済みか完了の依頼に満足度を答え、答え直せ、解決する前には答えられない")
    void theReporterRatesAResolvedRequestAndMayChangeTheRating() {
        String key = submit(null);
        assertThat(get(uri(key), alice)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(rate(key, 4, "早かった", alice)).hasStatus(HttpStatus.CONFLICT);

        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();
        MvcTestResult rated = rate(key, 4, " 早かった ", alice);
        assertThat(rated).hasStatusOk();
        assertThat(rated).bodyJson().extractingPath("$.rating").isEqualTo(4);
        assertThat(rated).bodyJson().extractingPath("$.comment").isEqualTo("早かった");

        assertThat(rate(key, 2, "", alice)).hasStatusOk();
        assertThat(get(uri(key), alice)).bodyJson().extractingPath("$.rating").isEqualTo(2);
        assertThat(get(uri(key), agent)).bodyJson().extractingPath("$.comment").isEqualTo("");

        assertThat(transition(key, "CLOSED", agent)).hasStatusOk();
        assertThat(rate(key, 5, "", alice)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-93", value = "満足度は 1〜5 で、コメントは 1,000 文字まで")
    void ratingsAreFromOneToFiveWithAShortComment() {
        String key = submit(null);
        transition(key, "RESOLVED", agent);

        assertThat(rate(key, 0, "", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(rate(key, 6, "", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(rate(key, 1, "あ".repeat(1001), alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(rate(key, 1, "あ".repeat(1000), alice)).hasStatusOk();
        assertThat(rate(key, 5, "", alice)).hasStatusOk();
        assertThat(put(uri(key), Map.of("comment", ""), alice)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-94", value = "満足度を答えられるのは報告者だけで、見られるのは報告者とスタッフだけ")
    void onlyTheReporterRatesAndOnlyTheReporterAndStaffSeeTheRating() {
        String key = submit(organizationId);
        transition(key, "RESOLVED", agent);
        assertThat(rate(key, 3, "普通", alice)).hasStatusOk();

        assertThat(rate(key, 1, "", bob)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(uri(key), bob)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(rate(key, 1, "", carol)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(uri(key), carol)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(rate(key, 1, "", agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(uri(key), agent)).bodyJson().extractingPath("$.rating").isEqualTo(3);
    }

    private static String uri(String key) {
        return "/api/requests/" + key + "/satisfaction";
    }

    private MvcTestResult rate(String key, int rating, String comment, RequestPostProcessor as) {
        return put(uri(key), Map.of("rating", rating, "comment", comment), as);
    }

    private String submit(@Nullable String sharedWith) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("requestTypeId", typeId);
        body.put("summary", "請求書が届かない");
        body.put("details", "");
        body.put("answers", Map.of());
        body.put("sharedWith", sharedWith);
        MvcTestResult created = post("/api/services/" + itServiceKey + "/requests", body, alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
