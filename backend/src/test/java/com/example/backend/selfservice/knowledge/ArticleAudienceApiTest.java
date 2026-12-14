package com.example.backend.selfservice.knowledge;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ArticleAudienceApiTest extends ApiTest {

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private RequestPostProcessor bob;
    private RequestPostProcessor carol;
    private String itServiceKey = "";
    private String articles = "";
    private String organizationA = "";
    private String organizationB = "";
    private String word = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("aud.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("aud.agent@example.com", "担当者", "AGENT");
        alice = signedIn("aud.alice@example.com", "アリス", "CUSTOMER");
        bob = signedIn("aud.bob@example.com", "ボブ", "CUSTOMER");
        carol = signedIn("aud.carol@example.com", "キャロル", "CUSTOMER");
        itServiceKey = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "公開範囲", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String suffix = " " + UUID.randomUUID();
        organizationA = organization("公開範囲の組織 A" + suffix, "aud.alice@example.com");
        organizationB = organization("公開範囲の組織 B" + suffix, "aud.bob@example.com");
        openPortalOnlyTo(itServiceKey, List.of(), List.of(organizationA, organizationB), admin);
        articles = "/api/services/" + itServiceKey + "/articles";
        word = "範囲" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Test
    @Requirement(
            id = "R69-0-363",
            value = "お客様は公開した記事のうち公開範囲に入るものだけを読め、一般公開は誰でも、サービスを契約している顧客と指定した顧客は契約の間だけ読め、スタッフだけと下書きは読めない")
    void customersSeeOnlyArticlesWithinTheirAudience() {
        String everyone = write(word + " 一般公開", "PUBLIC", List.of());
        String contracted = write(word + " 契約者", "CONTRACTED", List.of());
        String forA = write(word + " A だけ", "CUSTOMERS", List.of(Map.of("kind", "ORGANIZATION", "id", organizationA)));
        String staff = write(word + " 担当者だけ", "STAFF", List.of());

        assertThat(titles(get(articles, alice)))
                .containsExactlyInAnyOrder(word + " 一般公開", word + " 契約者", word + " A だけ");
        assertThat(titles(get(articles, bob))).containsExactlyInAnyOrder(word + " 一般公開", word + " 契約者");
        assertThat(titles(get(articles, agent))).hasSize(4);

        assertThat(get(articles + "/" + forA, bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(articles + "/" + staff, alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(articles, carol)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(articles + "/" + everyone, carol)).hasStatusOk();
        assertThat(get(articles + "/" + contracted, carol)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(articles + "/" + everyone + "/feedback", Map.of("helpful", true), carol))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(put(articles + "/" + contracted + "/feedback", Map.of("helpful", true), carol))
                .hasStatus(HttpStatus.NOT_FOUND);

        assertThat(readAll(helpCenter(carol), "$.articles[*].title")).containsExactly(word + " 一般公開");
        assertThat(readAll(helpCenter(bob), "$.articles[*].title"))
                .containsExactlyInAnyOrder(word + " 一般公開", word + " 契約者");
        assertThat(readAll(
                        mvc.get()
                                .uri(articles + "/suggestions")
                                .param("text", word + " A だけ")
                                .with(bob)
                                .exchange(),
                        "$[*].title"))
                .doesNotContain(word + " A だけ", word + " 担当者だけ");
    }

    @Test
    @Requirement(id = "R69-0-363")
    void anEndedContractHidesTheArticlesOfTheService() {
        write(word + " 契約者", "CONTRACTED", List.of());
        write(word + " A だけ", "CUSTOMERS", List.of(Map.of("kind", "ORGANIZATION", "id", organizationA)));
        jdbc.sql("UPDATE contracts SET ends_on = DATE '2000-01-02' WHERE organization_id = CAST(:organization AS uuid)")
                .param("organization", organizationA)
                .update();

        assertThat(get(articles, alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(helpCenter(alice), "$.articles[*].title")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-364", value = "指定した顧客の記事には存在する顧客を 1〜50 件選び、契約に限るサービスではその契約のある顧客に限り、ほかの公開範囲では顧客を選べない")
    void namedCustomersMustHaveAContractForTheService() {
        MvcTestResult named = post(
                articles,
                article(word, "CUSTOMERS", List.of(Map.of("kind", "ORGANIZATION", "id", organizationA))),
                agent);
        assertThat(named).hasStatus(HttpStatus.CREATED);
        assertThat(named).bodyJson().extractingPath("$.audience").isEqualTo("CUSTOMERS");
        assertThat(readAll(named, "$.customers[*].id")).containsExactly(organizationA);

        String outsider = organization("契約の無い組織 " + UUID.randomUUID(), "aud.carol@example.com");
        assertThat(post(
                        articles,
                        article(word, "CUSTOMERS", List.of(Map.of("kind", "ORGANIZATION", "id", outsider))),
                        agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        articles,
                        article(
                                word,
                                "CUSTOMERS",
                                List.of(Map.of(
                                        "kind",
                                        "COMPANY",
                                        "id",
                                        UUID.randomUUID().toString()))),
                        agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(articles, article(word, "CUSTOMERS", List.of()), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        articles,
                        article(word, "CONTRACTED", List.of(Map.of("kind", "ORGANIZATION", "id", organizationA))),
                        agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(articles, article(word, "EVERYONE", List.of()), agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-363")
    void rewritingTheNamedCustomersHandsTheArticleOver() {
        String article =
                write(word + " 引き継ぎ", "CUSTOMERS", List.of(Map.of("kind", "ORGANIZATION", "id", organizationA)));

        assertThat(put(
                        articles + "/" + article,
                        article(
                                word + " 引き継ぎ",
                                "CUSTOMERS",
                                List.of(Map.of("kind", "ORGANIZATION", "id", organizationB))),
                        agent))
                .hasStatusOk();

        assertThat(get(articles + "/" + article, alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(articles + "/" + article, bob)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-364")
    void aServiceOpenToEveryoneStillNeedsNamedCustomersThatExist() {
        String openKey = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", openKey, "name", "誰でも", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);

        assertThat(post(
                        "/api/services/" + openKey + "/articles",
                        article(
                                word,
                                "CUSTOMERS",
                                List.of(Map.of(
                                        "kind",
                                        "ORGANIZATION",
                                        "id",
                                        UUID.randomUUID().toString()))),
                        agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        "/api/services/" + openKey + "/articles",
                        article(word, "CUSTOMERS", List.of(Map.of("kind", "ORGANIZATION", "id", organizationA))),
                        agent))
                .hasStatus(HttpStatus.CREATED);
    }

    private String write(String title, String audience, List<Map<String, String>> customers) {
        MvcTestResult written = post(articles, article(title, audience, customers), agent);
        assertThat(written).hasStatus(HttpStatus.CREATED);
        return read(written, "$.id");
    }

    private static Map<String, Object> article(String title, String audience, List<Map<String, String>> customers) {
        return Map.of("title", title, "body", "本文", "published", true, "audience", audience, "customers", customers);
    }

    private List<String> titles(MvcTestResult result) {
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].title").stream()
                .filter(title -> title.startsWith(word))
                .toList();
    }

    private MvcTestResult helpCenter(RequestPostProcessor as) {
        return mvc.get()
                .uri("/api/help-center/search")
                .param("q", word)
                .with(as)
                .exchange();
    }

    private String organization(String name, String member) {
        String id = read(post("/api/organizations", Map.of("name", name), admin), "$.id");
        assertThat(post("/api/organizations/" + id + "/members", Map.of("email", member), admin))
                .hasStatus(HttpStatus.CREATED);
        return id;
    }
}
