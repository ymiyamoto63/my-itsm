package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class AttachmentApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor otherAgent;
    private RequestPostProcessor alice;
    private RequestPostProcessor bob;
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("attachment.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("attachment.agent@example.com", "担当者", "AGENT");
        otherAgent = signedIn("attachment.other-agent@example.com", "別の担当者", "AGENT");
        alice = signedIn("attachment.alice@example.com", "アリス", "CUSTOMER");
        bob = signedIn("attachment.bob@example.com", "ボブ", "CUSTOMER");
        itServiceKey = "AT" + KEYS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "添付", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-21", value = "依頼や返信に付けたファイルは依頼を見られる人だけがダウンロードでき、社内メモに付けたファイルはお客様には渡さない")
    void theReporterSendsAFileWithAReplyAndStaffDownloadIt() {
        String key = submit();
        MvcTestResult uploaded = upload("エラー画面.png", "image/png", "png-bytes", alice);
        assertThat(uploaded).hasStatus(HttpStatus.CREATED);
        String id = read(uploaded, "$.id");
        assertThat(read(uploaded, "$.fileName")).isEqualTo("エラー画面.png");
        assertThat(read(uploaded, "$.contentType")).isEqualTo("image/png");
        Integer size = JsonPath.read(body(uploaded), "$.size");
        assertThat(size).isEqualTo(9);

        assertThat(reply(key, "画面を付けます", List.of(id), alice)).hasStatus(HttpStatus.CREATED);

        MvcTestResult activity = get("/api/requests/" + key + "/activity", agent);
        assertThat(readAll(activity, "$[?(@.change.type == 'COMMENTED')].change.attachments[*].fileName"))
                .containsExactly("エラー画面.png");
        MvcTestResult downloaded = get("/api/attachments/" + id, agent);
        assertThat(downloaded).hasStatusOk();
        assertThat(body(downloaded)).isEqualTo("png-bytes");
        assertThat(downloaded.getResponse().getContentType()).isEqualTo("image/png");
        assertThat(downloaded.getResponse().getHeader("Content-Disposition"))
                .startsWith("attachment;")
                .contains("filename*=UTF-8''%E3%82%A8%E3%83%A9%E3%83%BC%E7%94%BB%E9%9D%A2.png");
        assertThat(get("/api/attachments/" + id, alice)).hasStatusOk();
        assertThat(get("/api/attachments/" + id, bob)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-22", value = "画像 (PNG・JPEG・GIF・WebP) のファイルだけを画面の中で見られ、ほかの形式はダウンロードだけができる")
    void imagesAreShownInPlaceToThoseWhoCanSeeThem() {
        String key = submit();
        MvcTestResult image = upload("画面.webp", "image/webp", "webp", alice);
        assertThat(JsonPath.<Boolean>read(body(image), "$.image")).isTrue();
        String id = read(image, "$.id");
        MvcTestResult page = upload("罠.svg", "image/svg+xml", "<svg/>", alice);
        assertThat(JsonPath.<Boolean>read(body(page), "$.image")).isFalse();
        String svg = read(page, "$.id");
        assertThat(reply(key, "画像です", List.of(id, svg), alice)).hasStatus(HttpStatus.CREATED);

        MvcTestResult preview = get("/api/attachments/" + id + "/preview", agent);
        assertThat(preview).hasStatusOk();
        assertThat(body(preview)).isEqualTo("webp");
        assertThat(preview.getResponse().getContentType()).isEqualTo("image/webp");
        assertThat(preview.getResponse().getHeader("Content-Disposition")).startsWith("inline;");
        assertThat(preview.getResponse().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(get("/api/attachments/" + id + "/preview", bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/attachments/" + svg + "/preview", agent)).hasStatus(HttpStatus.NOT_FOUND);
        MvcTestResult download = get("/api/attachments/" + svg, agent);
        assertThat(download).hasStatusOk();
        assertThat(download.getResponse().getHeader("Content-Security-Policy"))
                .isEqualTo("default-src 'none'; frame-ancestors 'none'; sandbox");
    }

    @Test
    @Requirement(id = "R69-0-21")
    void filesSentWithARequestStayWithIt() {
        String id = read(upload("見積.pdf", "application/pdf", "pdf", alice), "$.id");
        String bobs = read(upload("ボブの.txt", "text/plain", "bob", bob), "$.id");

        assertThat(submit(List.of(bobs))).hasStatus(HttpStatus.BAD_REQUEST);
        MvcTestResult created = submit(List.of(id));
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String key = read(created, "$.key");

        assertThat(readAll(get("/api/requests/" + key + "/attachments", agent), "$[*].fileName"))
                .containsExactly("見積.pdf");
        assertThat(body(get("/api/attachments/" + id, agent))).isEqualTo("pdf");
        assertThat(get("/api/attachments/" + id, alice)).hasStatusOk();
        assertThat(get("/api/attachments/" + id, bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/requests/" + key + "/attachments", bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(reply(key, "もう一度", List.of(id), alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get("/api/requests/" + submit() + "/attachments", alice), "$"))
                .isEmpty();
    }

    @Test
    void agentsOutsideTheItServiceCannotDownloadItsFiles() {
        String sentWithRequest = read(upload("見積.pdf", "application/pdf", "pdf", alice), "$.id");
        String key = read(submit(List.of(sentWithRequest)), "$.key");
        String sentWithReply = read(upload("画面.png", "image/png", "png", alice), "$.id");
        assertThat(reply(key, "画面です", List.of(sentWithReply), alice)).hasStatus(HttpStatus.CREATED);
        handOnlyTo(itServiceKey, List.of("attachment.agent@example.com"), admin);

        for (String id : List.of(sentWithRequest, sentWithReply)) {
            assertThat(get("/api/attachments/" + id, agent)).hasStatusOk();
            assertThat(get("/api/attachments/" + id, otherAgent)).hasStatus(HttpStatus.NOT_FOUND);
        }
        assertThat(get("/api/attachments/" + sentWithReply + "/preview", otherAgent))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-21")
    void customersCannotDownloadTheFilesOfAnInternalNote() {
        String key = submit();
        String shared = read(upload("手順.txt", "text/plain", "steps", agent), "$.id");
        String id = read(upload("調査ログ.txt", "text/plain", "log", agent), "$.id");

        assertThat(comment(key, "手順です", false, List.of(shared), agent)).hasStatus(HttpStatus.CREATED);
        assertThat(comment(key, "社内向けのログ", true, List.of(id), agent)).hasStatus(HttpStatus.CREATED);

        assertThat(get("/api/attachments/" + id, otherAgent)).hasStatusOk();
        assertThat(get("/api/attachments/" + shared, alice)).hasStatusOk();
        assertThat(get("/api/attachments/" + id, alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get("/api/requests/" + key + "/activity", alice), "$[*].change.attachments[*].fileName"))
                .containsExactly("手順.txt");
    }

    @Test
    @Requirement(id = "R69-0-23")
    void aFileNotSentYetIsOnlyForTheOneWhoUploadedIt() {
        String id = read(upload("下書き.txt", "text/plain", "draft", alice), "$.id");

        assertThat(get("/api/attachments/" + id, alice)).hasStatusOk();
        assertThat(get("/api/attachments/" + id, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/attachments/" + UUID.randomUUID(), alice)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-23", value = "送る前のファイルはアップロードした本人だけが見られ、本人がまだ送っていないファイルだけを 1 回だけ依頼やコメントに付けられる")
    void onlyYourOwnFilesNotSentYetCanBeAttached() {
        String key = submit();
        String bobs = read(upload("ボブの.txt", "text/plain", "bob", bob), "$.id");
        String alices = read(upload("アリスの.txt", "text/plain", "alice", alice), "$.id");

        assertThat(reply(key, "他人のファイル", List.of(bobs), alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(reply(key, "知らないファイル", List.of(UUID.randomUUID().toString()), alice))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(reply(key, "1 回目", List.of(alices, alices), alice)).hasStatus(HttpStatus.CREATED);
        assertThat(reply(key, "2 回目", List.of(alices), alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", alice),
                        "$[?(@.change.type == 'COMMENTED')].change.body"))
                .containsExactly("1 回目");
    }

    @Test
    @Requirement(id = "R69-0-19")
    void aCommentWithFilesNeedsNoText() {
        String key = submit();
        String id = read(upload("only.txt", "text/plain", "only", agent), "$.id");

        assertThat(comment(key, " ", false, List.of(), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(comment(key, " ", false, List.of(id), agent)).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "添付なし", "internal", false), agent))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-24")
    void aCommentHasAtMostTenFiles() {
        String key = submit();
        List<String> ids = IntStream.rangeClosed(1, 11)
                .mapToObj(n -> read(upload(n + ".txt", "text/plain", "file" + n, agent), "$.id"))
                .toList();

        assertThat(comment(key, "多すぎる", false, ids, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(comment(key, "10 件", false, ids.subList(0, 10), agent)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-24")
    void atMostThirtyFilesWaitToBeSent() {
        String email = "attachment.many." + System.nanoTime() + "@example.com";
        RequestPostProcessor many = signedIn(email, "多い人", "AGENT");
        String key = submit();
        List<String> waiting = IntStream.rangeClosed(1, 30)
                .mapToObj(n -> read(upload(n + ".txt", "text/plain", "file" + n, many), "$.id"))
                .toList();

        assertThat(upload("31.txt", "text/plain", "file31", many)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(upload("ボブの.txt", "text/plain", "bob", bob)).hasStatus(HttpStatus.CREATED);
        assertThat(comment(key, "送ります", false, waiting.subList(0, 10), many)).hasStatus(HttpStatus.CREATED);
        assertThat(upload("31.txt", "text/plain", "file31", many)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-24", value = "添付ファイルは 1 件 10 MB まで、1 つのコメントに 10 件まで、送る前のものは 1 人 30 件までで、1 日送らないと消える")
    void filesMustHaveContentWithinTheLimit() {
        assertThat(upload("empty.txt", "text/plain", "", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(upload("big.bin", "application/octet-stream", new byte[10 * 1024 * 1024 + 1], alice))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(upload("max.bin", "application/octet-stream", new byte[10 * 1024 * 1024], alice))
                .hasStatus(HttpStatus.CREATED);
        assertThat(upload("anonymous.txt", "text/plain", "x", anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void namesAndTypesAreMadeSafe() {
        MvcTestResult uploaded = upload("../..\\etc/pass\twd\n", "text/html; charset=utf-8", "x", alice);

        assertThat(read(uploaded, "$.fileName")).isEqualTo(".._.._etc_pass_wd");
        assertThat(read(uploaded, "$.contentType")).isEqualTo("text/html");
        assertThat(read(upload("odd", "not a type", "x", alice), "$.contentType"))
                .isEqualTo("application/octet-stream");
        assertThat(read(upload("blank", " ", "x", alice), "$.contentType")).isEqualTo("application/octet-stream");
        assertThat(read(upload("upper.PNG", "IMAGE/PNG", "x", alice), "$.contentType"))
                .isEqualTo("image/png");
        assertThat(upload("   ", "text/plain", "x", alice)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-24")
    void filesNotSentForADayAreDeletedOnTheNextUpload() {
        String stale = read(upload("古い.txt", "text/plain", "old", alice), "$.id");
        String bobs = read(upload("ボブの.txt", "text/plain", "bob", bob), "$.id");
        String sent = read(upload("送った.txt", "text/plain", "sent", alice), "$.id");
        assertThat(reply(submit(), "送ります", List.of(sent), alice)).hasStatus(HttpStatus.CREATED);
        jdbc.sql("UPDATE attachments SET uploaded_at = now() - interval '25 hours' WHERE id IN (:ids)")
                .param("ids", List.of(UUID.fromString(stale), UUID.fromString(bobs), UUID.fromString(sent)))
                .update();
        String recent = read(upload("新しい.txt", "text/plain", "new", alice), "$.id");

        upload("次.txt", "text/plain", "next", alice);

        assertThat(get("/api/attachments/" + stale, alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/attachments/" + recent, alice)).hasStatusOk();
        assertThat(get("/api/attachments/" + sent, alice)).hasStatusOk();
        assertThat(get("/api/attachments/" + bobs, bob)).hasStatusOk();
    }

    private MvcTestResult upload(String name, String type, String content, RequestPostProcessor as) {
        return upload(name, type, content.getBytes(StandardCharsets.UTF_8), as);
    }

    private MvcTestResult upload(String name, String type, byte[] content, RequestPostProcessor as) {
        return mvc.post()
                .uri("/api/attachments")
                .multipart()
                .file(new MockMultipartFile("file", name, type, content))
                .with(as)
                .with(csrf())
                .exchange();
    }

    private MvcTestResult reply(String key, String body, List<String> attachmentIds, RequestPostProcessor as) {
        return post("/api/requests/" + key + "/replies", Map.of("body", body, "attachmentIds", attachmentIds), as);
    }

    private MvcTestResult comment(
            String key, String body, boolean internal, List<String> attachmentIds, RequestPostProcessor as) {
        return post(
                "/api/requests/" + key + "/comments",
                Map.of("body", body, "internal", internal, "attachmentIds", attachmentIds),
                as);
    }

    private String submit() {
        MvcTestResult created = submit(List.of());
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private MvcTestResult submit(List<String> attachmentIds) {
        return post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of(
                        "requestTypeId",
                        typeId,
                        "summary",
                        "画面が固まる",
                        "details",
                        "",
                        "answers",
                        Map.of(),
                        "attachmentIds",
                        attachmentIds),
                alice);
    }
}
