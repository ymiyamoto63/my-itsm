package com.example.backend.selfservice.knowledge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class KnowledgeApiTest extends ApiTest {

    private static final AtomicInteger SERVICES = new AtomicInteger();
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 3};

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String itServiceKey = "";
    private String articles = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("kb.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("kb.agent@example.com", "担当者", "AGENT");
        alice = signedIn("kb.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = "KB" + SERVICES.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "記事", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        articles = "/api/services/" + itServiceKey + "/articles";
    }

    @Test
    @Requirement(id = "R69-0-361", value = "スタッフはサービスのナレッジに、題 120 文字・本文 20000 文字までの記事を書き、書き直し、公開し、消せる")
    void agentsWriteRewriteAndDeleteArticles() {
        MvcTestResult written = write(" VPN につながらない ", " 再起動してください。 ", false);
        assertThat(written).hasStatus(HttpStatus.CREATED);
        String id = read(written, "$.id");
        assertThat(written.getResponse().getHeader("Location")).isEqualTo(articles + "/" + id);
        assertThat(written).bodyJson().extractingPath("$.title").isEqualTo("VPN につながらない");
        assertThat(written).bodyJson().extractingPath("$.body").isEqualTo("再起動してください。");
        assertThat(written).bodyJson().extractingPath("$.published").isEqualTo(false);
        Instant writtenAt = Instant.parse(read(written, "$.updatedAt"));

        MvcTestResult rewritten = put(
                articles + "/" + id,
                Map.of(
                        "title",
                        "VPN",
                        "body",
                        "設定を確認します。",
                        "published",
                        true,
                        "audience",
                        "CONTRACTED",
                        "customers",
                        List.of()),
                agent);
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
        assertThat(put(
                        articles + "/" + id,
                        Map.of(
                                "title",
                                "x",
                                "body",
                                "x",
                                "published",
                                true,
                                "audience",
                                "CONTRACTED",
                                "customers",
                                List.of()),
                        agent))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-363")
    void staffSeeDraftsButCustomersOnlyReadPublishedArticles() {
        String draft = read(write("下書き", "まだ", false), "$.id");
        String published = read(write("公開", "どうぞ", true), "$.id");

        assertThat(readAll(get(articles, agent), "$[*].id")).containsExactly(published, draft);
        assertThat(readAll(get(articles, alice), "$[*].id")).containsExactly(published);
        assertThat(get(articles + "/" + published, alice)).hasStatusOk();
        assertThat(get(articles + "/" + draft, alice)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-361")
    void articlesBelongToTheirItService() {
        String id = read(write("VPN", "再起動", true), "$.id");
        String otherKey = itServiceKey + "X";
        assertThat(post("/api/services", Map.of("key", otherKey, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String other = "/api/services/" + otherKey + "/articles/" + id;

        assertThat(get(other, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(
                        other,
                        Map.of(
                                "title",
                                "x",
                                "body",
                                "x",
                                "published",
                                true,
                                "audience",
                                "CONTRACTED",
                                "customers",
                                List.of()),
                        agent))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(other, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(articles + "/" + id, agent)).hasStatusOk();
        assertThat(get("/api/services/NONE/articles", agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-362", value = "記事とサムネイルを書き、変え、消せるのはスタッフだけ")
    void onlyStaffWriteArticles() {
        String id = read(write("VPN", "再起動", true), "$.id");
        Map<String, Object> body =
                Map.of("title", "x", "body", "x", "published", true, "audience", "CONTRACTED", "customers", List.of());

        assertThat(post(articles, body, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(articles + "/" + id, body, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(articles + "/" + id, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(articles, body, admin)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-361")
    void titlesAndBodiesAreRequiredAndLimited() {
        assertThat(write(" ", "本文", false)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(write("題", " ", false)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(write("あ".repeat(121), "本文", false)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(write("あ".repeat(120), "あ".repeat(20_000), false)).hasStatus(HttpStatus.CREATED);
        assertThat(write("題", "あ".repeat(20_001), false)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(articles, Map.of("title", "題", "body", "本文"), agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-365", value = "記事は語の一部でも探せ、題に合うものを先に出し、探す語は 200 文字・10 語まで")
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
    @Requirement(id = "R69-0-363")
    void customersSearchOnlyPublishedArticles() {
        String published = read(write("VPN の設定", "手順", true), "$.id");
        write("VPN の下書き", "手順", false);

        assertThat(readAll(get(articles + "?q=VPN", alice), "$[*].id")).containsExactly(published);
    }

    @Test
    @Requirement(id = "R69-0-365")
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
    @Requirement(id = "R69-0-366", value = "お客様が依頼の件名を書いている間に、文が十分に重なる公開した記事を、題に合うものを先に 3 件まで提案する")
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
    @Requirement(id = "R69-0-367", value = "記事を読んだ人は役に立ったかを 1 人 1 票で答えられ、スタッフはその件数を見られる")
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

    @Test
    @Requirement(id = "R69-0-368", value = "スタッフは記事に 2 MB までの画像のサムネイルを付け、替え、外せる")
    void agentsSetReplaceAndRemoveThumbnails() {
        String id = read(write("VPN", "再起動", true), "$.id");
        String thumbnail = articles + "/" + id + "/thumbnail";
        assertThat(get(articles + "/" + id, agent))
                .bodyJson()
                .extractingPath("$.thumbnailUpdatedAt")
                .isNull();

        MvcTestResult set = upload(thumbnail, PNG, agent);
        assertThat(set).hasStatusOk().bodyJson().extractingPath("$.id").isEqualTo(id);
        Instant setAt = Instant.parse(read(set, "$.thumbnailUpdatedAt"));
        assertThat(read(get(articles, alice), "$[0].thumbnailUpdatedAt")).isEqualTo(setAt.toString());
        MvcTestResult shown = get(thumbnail, alice);
        assertThat(shown).hasStatusOk().hasContentType("image/png");
        assertThat(shown.getResponse().getContentAsByteArray()).isEqualTo(PNG);
        assertThat(shown.getResponse().getHeader("Cache-Control")).isEqualTo("max-age=31536000, private");

        MvcTestResult replaced = upload(thumbnail, JPEG, agent);
        assertThat(Instant.parse(read(replaced, "$.thumbnailUpdatedAt"))).isAfter(setAt);
        assertThat(get(thumbnail, alice)).hasContentType("image/jpeg");

        MvcTestResult removed = delete(thumbnail, agent);
        assertThat(removed)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.thumbnailUpdatedAt")
                .isNull();
        assertThat(get(thumbnail, alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(thumbnail, agent)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-362")
    void onlyStaffSetThumbnailsAndCustomersOnlySeeThoseOfPublishedArticles() {
        String draft = read(write("下書き", "まだ", false), "$.id");
        String thumbnail = articles + "/" + draft + "/thumbnail";
        assertThat(upload(thumbnail, PNG, admin)).hasStatusOk();

        assertThat(get(thumbnail, agent)).hasStatusOk();
        assertThat(get(thumbnail, alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(upload(thumbnail, PNG, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(thumbnail, alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-368")
    void thumbnailsAreSmallImagesOfExistingArticles() {
        String id = read(write("VPN", "再起動", true), "$.id");
        String thumbnail = articles + "/" + id + "/thumbnail";
        byte[] largest = Arrays.copyOf(PNG, 2 * 1024 * 1024);

        assertThat(upload(thumbnail, "<svg/>".getBytes(StandardCharsets.UTF_8), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(upload(thumbnail, Arrays.copyOf(largest, largest.length + 1), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(upload(thumbnail, largest, agent)).hasStatusOk();
        assertThat(get(thumbnail, agent).getResponse().getContentAsByteArray()).isEqualTo(largest);

        String missing = articles + "/" + UUID.randomUUID() + "/thumbnail";
        assertThat(upload(missing, PNG, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(missing, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(missing, agent)).hasStatus(HttpStatus.NOT_FOUND);
        String otherKey = itServiceKey + "X";
        assertThat(post("/api/services", Map.of("key", otherKey, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String other = "/api/services/" + otherKey + "/articles/" + id + "/thumbnail";
        assertThat(upload(other, PNG, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(other, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(other, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(thumbnail, agent)).hasStatusOk();
    }

    private MvcTestResult upload(String uri, byte[] image, RequestPostProcessor as) {
        return mvc.put()
                .uri(uri)
                .with(as)
                .with(csrf())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .content(image)
                .exchange();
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
        return post(
                articles,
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
                agent);
    }
}
