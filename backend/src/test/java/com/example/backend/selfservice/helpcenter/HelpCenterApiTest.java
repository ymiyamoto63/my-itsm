package com.example.backend.selfservice.helpcenter;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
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
        itService(first, "総務のサービス");
        itService(second, "IT のサービス");
    }

    @Test
    @Requirement(id = "R69-0-359", value = "ヘルプセンターでは、すべての語を含むリクエストタイプと公開した記事を、使えるサービスをまたいで探せ、語が無ければ何も出さない")
    void customersFindRequestTypesAndPublishedArticlesOfEveryItService() {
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
        assertThat(readAll(found, "$.requestTypes[*].itService.name")).containsExactly("IT のサービス", "総務のサービス");
        assertThat(readAll(found, "$.articles[*].title")).containsExactlyInAnyOrder("HC" + run() + "ワード の設定", "別の記事");
        assertThat(readAll(found, "$.articles[*].itService.key")).containsExactlyInAnyOrder(first, second);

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
    @Requirement(id = "R69-0-360", value = "ヘルプセンターの検索結果は、リクエストタイプと記事をそれぞれ 10 件まで出す")
    void resultsAreLimited() {
        IntStream.rangeClosed(0, HelpCenterResults.LIMIT).forEach(n -> {
            requestType(first, "依頼 " + n + " " + word, "", "SERVICE_REQUEST");
            article(first, "記事 " + n + " " + word, "本文", true);
        });

        MvcTestResult found = search(word, alice);
        assertThat(readAll(found, "$.requestTypes[*].name")).hasSize(HelpCenterResults.LIMIT);
        assertThat(readAll(found, "$.articles[*].title")).hasSize(HelpCenterResults.LIMIT);
    }

    @Test
    @Requirement(id = "R72-1-2", value = "ヘルプセンターの検索は、管理者とエージェントには問題と変更のリクエストタイプだけを出す")
    void staffFindOnlyTheRequestTypesTheyRaise() {
        requestType(first, "障害の連絡 " + word, "", "INCIDENT");
        requestType(first, "相談 " + word, "", "SERVICE_REQUEST");
        requestType(first, "原因の調査 " + word, "", "PROBLEM");
        requestType(first, "設定の変更 " + word, "", "CHANGE");

        for (RequestPostProcessor staff : List.of(agent, admin)) {
            assertThat(readAll(search(word, staff), "$.requestTypes[*].name"))
                    .containsExactlyInAnyOrder("原因の調査 " + word, "設定の変更 " + word);
        }
        assertThat(readAll(search(word, alice), "$.requestTypes[*].name"))
                .containsExactlyInAnyOrder("障害の連絡 " + word, "相談 " + word, "設定の変更 " + word);
    }

    private int run() {
        return RUNS.get();
    }

    private MvcTestResult search(String q, RequestPostProcessor as) {
        return mvc.get().uri("/api/help-center/search").param("q", q).with(as).exchange();
    }

    private void itService(String key, String name) {
        assertThat(post("/api/services", Map.of("key", key, "name", name, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    private void requestType(String key, String name, String description, String category) {
        assertThat(post(
                        "/api/services/" + key + "/request-types",
                        Map.of("name", name, "description", description, "workCategory", category, "fields", List.of()),
                        admin))
                .hasStatus(HttpStatus.CREATED);
    }

    private void article(String key, String title, String body, boolean published) {
        assertThat(post(
                        "/api/services/" + key + "/articles",
                        Map.of(
                                "title",
                                title,
                                "body",
                                body,
                                "published",
                                published,
                                "audience",
                                "CONTRACTED",
                                "customers",
                                List.of()),
                        agent))
                .hasStatus(HttpStatus.CREATED);
    }
}
