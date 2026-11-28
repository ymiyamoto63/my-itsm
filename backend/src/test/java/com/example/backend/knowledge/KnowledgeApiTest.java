package com.example.backend.knowledge;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class KnowledgeApiTest extends ApiTest {

    private static final AtomicInteger PROJECTS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String projectKey = "";
    private String articles = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("kb.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("kb.agent@example.com", "担当者", "AGENT");
        alice = signedIn("kb.alice@example.com", "アリス", "CUSTOMER");
        projectKey = "KB" + PROJECTS.incrementAndGet();
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "記事", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        articles = "/api/projects/" + projectKey + "/articles";
    }

    @Test
    void agentsWriteRewriteAndDeleteArticles() {
        MvcTestResult written = write(" VPN につながらない ", " 再起動してください。 ", false);
        assertThat(written).hasStatus(HttpStatus.CREATED);
        String id = read(written, "$.id");
        assertThat(written.getResponse().getHeader("Location")).isEqualTo(articles + "/" + id);
        assertThat(written).bodyJson().extractingPath("$.title").isEqualTo("VPN につながらない");
        assertThat(written).bodyJson().extractingPath("$.body").isEqualTo("再起動してください。");
        assertThat(written).bodyJson().extractingPath("$.published").isEqualTo(false);
        Instant writtenAt = Instant.parse(read(written, "$.updatedAt"));

        MvcTestResult rewritten =
                put(articles + "/" + id, Map.of("title", "VPN", "body", "設定を確認します。", "published", true), agent);
        assertThat(rewritten)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.published")
                .isEqualTo(true);
        assertThat(Instant.parse(read(rewritten, "$.updatedAt"))).isAfter(writtenAt);
        assertThat(get(articles + "/" + id, agent))
                .bodyJson()
                .extractingPath("$.body")
                .isEqualTo("設定を確認します。");

        assertThat(delete(articles + "/" + id, agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get(articles + "/" + id, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(articles + "/" + id, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(articles + "/" + id, Map.of("title", "x", "body", "x", "published", true), agent))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void staffSeeDraftsButCustomersOnlyReadPublishedArticles() {
        String draft = read(write("下書き", "まだ", false), "$.id");
        String published = read(write("公開", "どうぞ", true), "$.id");

        assertThat(readAll(get(articles, agent), "$[*].id")).containsExactly(published, draft);
        assertThat(readAll(get(articles, alice), "$[*].id")).containsExactly(published);
        assertThat(get(articles + "/" + published, alice)).hasStatusOk();
        assertThat(get(articles + "/" + draft, alice)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void articlesBelongToTheirProject() {
        String id = read(write("VPN", "再起動", true), "$.id");
        String otherKey = projectKey + "X";
        assertThat(post("/api/projects", Map.of("key", otherKey, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String other = "/api/projects/" + otherKey + "/articles/" + id;

        assertThat(get(other, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(other, Map.of("title", "x", "body", "x", "published", true), agent))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(other, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(articles + "/" + id, agent)).hasStatusOk();
        assertThat(get("/api/projects/NONE/articles", agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void onlyStaffWriteArticles() {
        String id = read(write("VPN", "再起動", true), "$.id");
        Map<String, Object> body = Map.of("title", "x", "body", "x", "published", true);

        assertThat(post(articles, body, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(articles + "/" + id, body, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(articles + "/" + id, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(articles, body, admin)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void titlesAndBodiesAreRequiredAndLimited() {
        assertThat(write(" ", "本文", false)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(write("題", " ", false)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(write("あ".repeat(121), "本文", false)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(write("あ".repeat(120), "あ".repeat(20_000), false)).hasStatus(HttpStatus.CREATED);
        assertThat(write("題", "あ".repeat(20_001), false)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(articles, Map.of("title", "題", "body", "本文"), agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void searchFindsPartialWordsAndRanksTitleMatchesFirst() {
        String inBody = read(write("パスワードの再設定", "VPN のパスワードとは別です。", true), "$.id");
        String inTitle = read(write("ＶＰＮにつながらない", "再起動してください。", true), "$.id");
        String unrelated = read(write("プリンター", "用紙を補充します。", true), "$.id");

        assertThat(search("vpn")).containsExactly(inTitle, inBody);
        assertThat(search("  つながら  ")).containsExactly(inTitle);
        assertThat(search("vpn　パスワード")).containsExactly(inBody);
        assertThat(search("")).containsExactly(unrelated, inTitle, inBody);
        assertThat(search("%")).isEmpty();
        assertThat(search("_")).isEmpty();
        assertThat(search("\\")).isEmpty();
    }

    @Test
    void customersSearchOnlyPublishedArticles() {
        String published = read(write("VPN の設定", "手順", true), "$.id");
        write("VPN の下書き", "手順", false);

        assertThat(readAll(get(articles + "?q=VPN", alice), "$[*].id")).containsExactly(published);
    }

    @Test
    void searchesAreLimited() {
        assertThat(get(articles + "?q=" + "a".repeat(201), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(articles + "?q=" + "a".repeat(200), agent)).hasStatusOk();
        assertThat(mvc.get().uri(articles).param("q", words(11)).with(agent).exchange())
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get()
                        .uri(articles)
                        .param("q", words(10) + " w0")
                        .with(agent)
                        .exchange())
                .hasStatusOk();
    }

    @Test
    void customersAreOfferedPublishedArticlesLikeWhatTheyAreWriting() {
        String vpn = read(write("VPN につながらないとき", "再起動してください。", true), "$.id");
        write("VPN の下書き", "まだ", false);
        write("プリンター", "用紙を補充します。", true);

        MvcTestResult suggested = mvc.get()
                .uri(articles + "/suggestions")
                .param("text", "VPNにつながらない")
                .with(alice)
                .exchange();
        assertThat(readAll(suggested, "$[*].id")).containsExactly(vpn);
        assertThat(mvc.get()
                        .uri(articles + "/suggestions")
                        .param("text", "あ".repeat(256))
                        .with(alice)
                        .exchange())
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void readersSayWhetherAnArticleHelped() {
        String id = read(write("VPN", "再起動", true), "$.id");
        String draft = read(write("下書き", "まだ", false), "$.id");
        RequestPostProcessor bob = signedIn("kb.bob@example.com", "ボブ", "CUSTOMER");

        assertThat(rate(id, true, alice)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(rate(id, false, bob)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(rate(id, true, bob)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(rate(id, false, agent)).hasStatus(HttpStatus.NO_CONTENT);
        MvcTestResult rated = get(articles + "/" + id, agent);
        assertThat(rated).bodyJson().extractingPath("$.helpful").isEqualTo(2);
        assertThat(rated).bodyJson().extractingPath("$.unhelpful").isEqualTo(1);

        assertThat(rate(draft, true, alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(articles + "/" + id + "/feedback", Map.of(), alice)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult rate(String id, boolean helpful, RequestPostProcessor as) {
        return put(articles + "/" + id + "/feedback", Map.of("helpful", helpful), as);
    }

    private static String words(int count) {
        return IntStream.range(0, count).mapToObj(i -> "w" + i).collect(Collectors.joining(" "));
    }

    private List<String> search(String query) {
        return readAll(mvc.get().uri(articles).param("q", query).with(agent).exchange(), "$[*].id");
    }

    private MvcTestResult write(String title, String body, boolean published) {
        return post(articles, Map.of("title", title, "body", body, "published", published), agent);
    }
}
