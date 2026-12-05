package com.example.backend.selfservice.helpcenter;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.selfservice.helpcenter.domain.HelpCenterResults;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class HelpCenterApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String word = "";
    private String first = "";
    private String second = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("hc.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("hc.agent@example.com", "担当者", "AGENT");
        alice = signedIn("hc.alice@example.com", "アリス", "CUSTOMER");
        int run = RUNS.incrementAndGet();
        word = "ｈｃ" + run + "ワード";
        first = "HCA" + run;
        second = "HCB" + run;
        supportDesk(first, "総務のサポート窓口");
        supportDesk(second, "IT のサポート窓口");
    }

    @Test
    void customersFindRequestTypesAndPublishedArticlesOfEverySupportDesk() {
        requestType(first, "備品の購入 hc" + run() + "ワード", "", "SERVICE_REQUEST");
        requestType(second, "VPN の相談", "hc" + run() + "ワード のとき", "SERVICE_REQUEST");
        requestType(second, "障害の調査 hc" + run() + "ワード", "", "PROBLEM");
        requestType(second, "関係ない", "", "SERVICE_REQUEST");
        article(second, "HC" + run() + "ワード の設定", "本文", true);
        article(first, "下書き", "hc" + run() + "ワード", false);
        article(first, "別の記事", "VPN の hc" + run() + "ワード", true);

        MvcTestResult found = search("  hc" + run() + "ワード ", alice);
        assertThat(found).hasStatusOk();
        assertThat(readAll(found, "$.requestTypes[*].name")).containsExactly("VPN の相談", "備品の購入 hc" + run() + "ワード");
        assertThat(readAll(found, "$.requestTypes[*].supportDesk.name")).containsExactly("IT のサポート窓口", "総務のサポート窓口");
        assertThat(readAll(found, "$.articles[*].title")).containsExactlyInAnyOrder("HC" + run() + "ワード の設定", "別の記事");
        assertThat(readAll(found, "$.articles[*].supportDesk.key")).containsExactlyInAnyOrder(first, second);

        assertThat(readAll(search(word + " VPN", alice), "$.requestTypes[*].name"))
                .containsExactly("VPN の相談");
        assertThat(readAll(search(word, agent), "$.requestTypes[*].name")).contains("障害の調査 hc" + run() + "ワード");
        assertThat(readAll(search(word, agent), "$.articles[*].title")).doesNotContain("下書き");
        assertThat(readAll(search("", alice), "$.requestTypes[*]")).isEmpty();
        assertThat(readAll(search(" ", alice), "$.articles[*]")).isEmpty();
        assertThat(get("/api/help-center/search?q=" + word, anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(search("x".repeat(201), alice)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void resultsAreLimited() {
        IntStream.rangeClosed(0, HelpCenterResults.LIMIT).forEach(n -> {
            requestType(first, "依頼 " + n + " " + word, "", "SERVICE_REQUEST");
            article(first, "記事 " + n + " " + word, "本文", true);
        });

        MvcTestResult found = search(word, alice);
        assertThat(readAll(found, "$.requestTypes[*].name")).hasSize(HelpCenterResults.LIMIT);
        assertThat(readAll(found, "$.articles[*].title")).hasSize(HelpCenterResults.LIMIT);
    }

    private int run() {
        return RUNS.get();
    }

    private MvcTestResult search(String q, RequestPostProcessor as) {
        return mvc.get().uri("/api/help-center/search").param("q", q).with(as).exchange();
    }

    private void supportDesk(String key, String name) {
        assertThat(post("/api/support-desks", Map.of("key", key, "name", name, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    private void requestType(String key, String name, String description, String category) {
        assertThat(post(
                        "/api/support-desks/" + key + "/request-types",
                        Map.of("name", name, "description", description, "workCategory", category, "fields", List.of()),
                        admin))
                .hasStatus(HttpStatus.CREATED);
    }

    private void article(String key, String title, String body, boolean published) {
        assertThat(post(
                        "/api/support-desks/" + key + "/articles",
                        Map.of("title", title, "body", body, "published", published),
                        agent))
                .hasStatus(HttpStatus.CREATED);
    }
}
