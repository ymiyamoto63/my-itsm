package com.example.backend.servicedesk.servicefile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ServiceFileApiTest extends ApiTest {

    private RequestPostProcessor admin;
    private RequestPostProcessor lead;
    private RequestPostProcessor otherLead;
    private RequestPostProcessor regular;
    private RequestPostProcessor outsider;
    private RequestPostProcessor alice;
    private RequestPostProcessor bob;
    private String itServiceKey = "";
    private String files = "";
    private String organizationA = "";
    private String leadEmail = "";
    private String otherLeadEmail = "";

    @BeforeEach
    void setUp() {
        String run = UUID.randomUUID().toString().substring(0, 8);
        admin = signedIn("file.admin@example.com", "管理者", "ADMIN");
        leadEmail = "file.lead." + run + "@example.com";
        otherLeadEmail = "file.other-lead." + run + "@example.com";
        lead = signedIn(leadEmail, "責任者", "AGENT");
        otherLead = signedIn(otherLeadEmail, "もう一人の責任者", "AGENT");
        regular = signedIn("file.regular." + run + "@example.com", "社員", "AGENT");
        outsider = signedIn("file.outsider." + run + "@example.com", "よその担当者", "AGENT");
        alice = signedIn("file.alice." + run + "@example.com", "アリス", "CUSTOMER");
        bob = signedIn("file.bob." + run + "@example.com", "ボブ", "CUSTOMER");
        itServiceKey = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "配布", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        handOnlyTo(itServiceKey, List.of(leadEmail, otherLeadEmail, "file.regular." + run + "@example.com"), admin);
        setDepartmentRole(itServiceKey, leadEmail, "LEAD");
        setDepartmentRole(itServiceKey, otherLeadEmail, "LEAD");
        organizationA = organization("配布の組織 A " + run, "file.alice." + run + "@example.com");
        String organizationB = organization("配布の組織 B " + run, "file.bob." + run + "@example.com");
        openPortalOnlyTo(itServiceKey, List.of(), List.of(organizationA, organizationB), admin);
        Map<String, Object> standardChange = new HashMap<>(
                Map.of("name", "定型の変更", "description", "", "workCategory", "CHANGE", "fields", List.of()));
        standardChange.put("standardChange", true);
        assertThat(post("/api/services/" + itServiceKey + "/request-types", standardChange, admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "変更", "description", "", "workCategory", "CHANGE", "fields", List.of()),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        files = "/api/services/" + itServiceKey + "/files";
    }

    @Test
    @Requirement(id = "R69-0-95", value = "主管部の責任者が指定した顧客かスタッフだけに配る配布ファイルはすぐ公開され、公開範囲のお客様だけが見てダウンロードできる")
    void aLeadPublishesToNamedCustomersAtOnce() {
        MvcTestResult uploaded = upload("手順書", "CUSTOMERS", List.of(organizationA), null, lead);

        assertThat(uploaded).hasStatus(HttpStatus.CREATED);
        assertThat(read(uploaded, "$.state")).isEqualTo("PUBLISHED");
        assertThat(uploaded).bodyJson().extractingPath("$.approvalRequest").isNull();
        String id = read(uploaded, "$.id");

        assertThat(readAll(get(files, alice), "$[*].title")).containsExactly("手順書");
        assertThat(get(files, alice)).bodyJson().extractingPath("$[0].uploader").isNull();
        assertThat(readAll(get(files, alice), "$[0].customers[*]")).isEmpty();
        assertThat(readAll(get(files, lead), "$[0].customers[*].kind")).containsExactly("ORGANIZATION");
        assertThat(readAll(get(files, lead), "$[0].customers[*].id")).containsExactly(organizationA);
        MvcTestResult downloaded = get(files + "/" + id, alice);
        assertThat(downloaded).hasStatusOk();
        assertThat(downloaded.getResponse().getContentAsByteArray())
                .isEqualTo("手順書の中身".getBytes(StandardCharsets.UTF_8));
        assertThat(downloaded.getResponse().getHeader("Content-Disposition")).startsWith("attachment");

        assertThat(readAll(get(files, bob), "$[*].title")).isEmpty();
        assertThat(get(files + "/" + id, bob)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-96", value = "社員が上げた配布ファイルは、主管部の責任者が変更の依頼で承認するまでお客様に見えず、承認されると公開される")
    void aRegularMembersFileWaitsForALeadToApprove() {
        MvcTestResult uploaded = upload("設定例", "CUSTOMERS", List.of(organizationA), null, regular);

        assertThat(uploaded).hasStatus(HttpStatus.CREATED);
        assertThat(read(uploaded, "$.state")).isEqualTo("AWAITING_APPROVAL");
        String request = read(uploaded, "$.approvalRequest");
        String id = read(uploaded, "$.id");
        assertThat(readAll(get(files, alice), "$[*].title")).isEmpty();
        assertThat(get(files + "/" + id, alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(files, regular), "$[*].state")).containsExactly("AWAITING_APPROVAL");

        MvcTestResult change = get("/api/requests/" + request, lead);
        assertThat(read(change, "$.summary")).isEqualTo("配布ファイルの公開: 設定例");
        assertThat(read(change, "$.workCategory")).isEqualTo("CHANGE");
        assertThat(read(change, "$.requestTypeName")).isEqualTo("変更");
        assertThat(read(change, "$.details")).isEqualTo("ファイル: 設定例.txt\n公開範囲: 指定した顧客");
        assertThat(readAll(change, "$.approval.approvers[*].displayName")).containsExactlyInAnyOrder("責任者", "もう一人の責任者");
        assertThat(readAll(get("/api/requests/" + request + "/attachments", lead), "$[*].fileName"))
                .containsExactly("設定例.txt");
        assertThat(mailpit.receivedBy(leadEmail))
                .extracting(ReceivedMail::subject)
                .anyMatch(subject -> subject.contains("承認をお願いします"));

        assertThat(post("/api/requests/" + request + "/approval", Map.of("decision", "APPROVED"), lead))
                .hasStatusOk();

        assertThat(readAll(get(files, alice), "$[*].title")).containsExactly("設定例");
        assertThat(get(files + "/" + id, alice)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-97", value = "すべての顧客に配る配布ファイルは、上げた人のほかの責任者の承認が要り、却下されると公開されない")
    void aFileForEveryCustomerNeedsAnotherLeadAndCanBeDeclined() {
        MvcTestResult uploaded = upload("全員向け", "CONTRACTED", List.of(), null, lead);

        assertThat(read(uploaded, "$.state")).isEqualTo("AWAITING_APPROVAL");
        String request = read(uploaded, "$.approvalRequest");
        assertThat(readAll(get("/api/requests/" + request, lead), "$.approval.approvers[*].displayName"))
                .containsExactly("もう一人の責任者");

        assertThat(post("/api/requests/" + request + "/approval", Map.of("decision", "DECLINED"), otherLead))
                .hasStatusOk();

        assertThat(readAll(get(files, lead), "$[*].state")).containsExactly("DECLINED");
        assertThat(readAll(get(files, alice), "$[*].title")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-100")
    void anUploadedFileIsUsedOnlyOnce() {
        String attachment = read(attach("一度だけ", lead), "$.id");

        assertThat(post(files, body(attachment, "一度だけ", "STAFF", List.of(), null), lead))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post(files, body(attachment, "二度目", "STAFF", List.of(), null), lead))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-96")
    void theFileApprovalReplacesTheApprovalAskedOnArrival() {
        askForApprovalOnArrival(itServiceKey, List.of(otherLeadEmail), admin);

        String request =
                read(upload("到着時の承認", "CUSTOMERS", List.of(organizationA), null, regular), "$.approvalRequest");

        assertThat(readAll(get("/api/requests/" + request, lead), "$.approval.approvers[*].displayName"))
                .containsExactlyInAnyOrder("責任者", "もう一人の責任者");
    }

    @Test
    @Requirement(id = "R69-0-98", value = "承認できるほかの責任者がいないか、サービスに変更のリクエストタイプが無ければ、承認の要る配布ファイルは上げられない")
    void aSoleLeadCannotPublishToEveryCustomer() {
        jdbc.sql("DELETE FROM department_members m USING users u WHERE u.id = m.user_id AND u.email = :email")
                .param("email", otherLeadEmail)
                .update();

        assertThat(upload("全員向け", "PUBLIC", List.of(), null, lead)).hasStatus(HttpStatus.CONFLICT);
        assertThat(upload("限定", "CUSTOMERS", List.of(organizationA), null, lead))
                .hasStatus(HttpStatus.CREATED);
        assertThat(readAll(get(files, lead), "$[*].title")).containsExactly("限定");
    }

    @Test
    @Requirement(id = "R69-0-98")
    void aServiceWithoutAChangeRequestTypeCannotTakeFilesThatNeedApproval() {
        jdbc.sql("DELETE FROM request_types t USING services s WHERE s.id = t.service_id AND s.key = :key")
                .param("key", itServiceKey)
                .update();

        assertThat(upload("全員向け", "CONTRACTED", List.of(), null, lead)).hasStatus(HttpStatus.CONFLICT);
        assertThat(readAll(get(files, lead), "$[*].title")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-99", value = "公開の期限を過ぎた配布ファイルはお客様に見えなくなり、期限には未来の日時しか決められない")
    void anExpiredFileDisappearsForCustomers() {
        String expiry = time.instant().plus(Duration.ofDays(1)).toString();
        String id = read(upload("期限付き", "CUSTOMERS", List.of(organizationA), expiry, lead), "$.id");
        assertThat(readAll(get(files, alice), "$[*].title")).containsExactly("期限付き");

        time.advance(Duration.ofDays(2));

        assertThat(readAll(get(files, alice), "$[*].title")).isEmpty();
        assertThat(get(files + "/" + id, alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(files, lead), "$[*].title")).containsExactly("期限付き");
        assertThat(upload("過去", "CUSTOMERS", List.of(organizationA), expiry, lead))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-100", value = "配布ファイルを上げられるのはサービスを扱うスタッフだけで、自分のアップロードを 1 度だけ使い、契約のある顧客にだけ配れる")
    void onlyHandlersUploadTheirOwnFiles() {
        assertThat(upload("よそ", "CUSTOMERS", List.of(organizationA), null, outsider))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(files, outsider)).hasStatus(HttpStatus.NOT_FOUND);
        String othersUpload = read(attach("他人のファイル", regular), "$.id");
        assertThat(post(files, body(othersUpload, "他人", "CUSTOMERS", List.of(organizationA), null), lead))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(upload("契約の無い顧客", "CUSTOMERS", List.of(UUID.randomUUID().toString()), null, lead))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(files, Map.of("title", "空"), alice)).hasStatus(HttpStatus.BAD_REQUEST);
        String customersUpload = read(attach("お客様のファイル", alice), "$.id");
        assertThat(post(files, body(customersUpload, "お客様", "PUBLIC", List.of(), null), alice))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-101", value = "配布ファイルを消せるのは上げた人と主管部の責任者だけ")
    void theUploaderAndLeadsDeleteFiles() {
        String byRegular = read(upload("社員の", "STAFF", List.of(), null, regular), "$.id");
        String byLead = read(upload("責任者の", "STAFF", List.of(), null, lead), "$.id");

        assertThat(delete(files + "/" + byLead, regular)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(files + "/" + byRegular, regular)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete(files + "/" + byLead, otherLead)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete(files + "/" + byLead, otherLead)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(files, lead), "$[*].title")).isEmpty();
    }

    @Test
    @Requirement(id = "R64-1-1", value = "PDF・画像・テキストの配布ファイルは、読める人がアプリの画面の中でプレビューでき、ほかの形式はプレビューさせない")
    void readersPreviewOnlyTheFilesThatABrowserShowsSafely() {
        String pdf = publish("runbook.pdf", "application/pdf", "%PDF-1.4 手順".getBytes(StandardCharsets.UTF_8));
        String image = publish("diagram.png", "image/png", "png".getBytes(StandardCharsets.UTF_8));
        String text = publish("vpn.txt", "text/plain", "VPN の手順".getBytes(StandardCharsets.UTF_8));
        String html = publish("page.html", "text/html", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        String svg = publish("logo.svg", "image/svg+xml", "<svg/>".getBytes(StandardCharsets.UTF_8));
        String sheet = publish("ledger.xlsx", "application/octet-stream", "xlsx".getBytes(StandardCharsets.UTF_8));
        String log = publish("server.log", "application/octet-stream", "起動した".getBytes(StandardCharsets.UTF_8));

        assertThat(get(files, alice))
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(List.of(
                        Map.of("fileName", "server.log", "previewable", true),
                        Map.of("fileName", "ledger.xlsx", "previewable", false),
                        Map.of("fileName", "logo.svg", "previewable", false),
                        Map.of("fileName", "page.html", "previewable", false),
                        Map.of("fileName", "vpn.txt", "previewable", true),
                        Map.of("fileName", "diagram.png", "previewable", true),
                        Map.of("fileName", "runbook.pdf", "previewable", true))));

        MvcTestResult shown = get(files + "/" + pdf + "/preview", alice);
        assertThat(shown).hasStatusOk();
        assertThat(shown.getResponse().getContentType()).isEqualTo("application/pdf");
        assertThat(shown.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION))
                .startsWith("inline")
                .contains("runbook.pdf");
        assertThat(shown.getResponse().getHeader("Content-Security-Policy"))
                .isEqualTo("default-src 'none'; frame-ancestors 'self'");
        assertThat(shown.getResponse().getHeader("X-Frame-Options")).isEqualTo("SAMEORIGIN");
        assertThat(shown.getResponse().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");

        MvcTestResult picture = get(files + "/" + image + "/preview", regular);
        assertThat(picture.getResponse().getContentType()).isEqualTo("image/png");
        assertThat(picture.getResponse().getHeader("Content-Security-Policy"))
                .isEqualTo("default-src 'none'; frame-ancestors 'self'; sandbox");
        assertThat(get(files + "/" + text + "/preview", regular).getResponse().getContentType())
                .isEqualTo("text/plain;charset=UTF-8");
        assertThat(get(files + "/" + log + "/preview", regular).getResponse().getContentType())
                .isEqualTo("text/plain;charset=UTF-8");
        assertThat(get(files + "/" + pdf, alice).getResponse().getHeader("X-Frame-Options"))
                .isEqualTo("DENY");

        for (String hidden : List.of(html, svg, sheet)) {
            assertThat(get(files + "/" + hidden + "/preview", lead)).hasStatus(HttpStatus.NOT_FOUND);
        }
        assertThat(get(files + "/" + pdf + "/preview", bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(files + "/" + pdf + "/preview", outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(files + "/" + UUID.randomUUID() + "/preview", lead)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R64-1-1")
    void aPreviewOfTextInShiftJisReadsAsUtf8() throws Exception {
        String text = "社内の手順 (Shift_JIS)";
        String id = publish("sjis.txt", "text/plain", text.getBytes(Charset.forName("windows-31j")));

        MvcTestResult shown = get(files + "/" + id + "/preview", regular);
        assertThat(shown.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .isEqualTo(text);
    }

    @Test
    @Requirement(id = "R64-2-1", value = "配布ファイルには種別 (日次レポート・月次レポート・マニュアル・その他) を付けて登録し、一覧で種別を返す")
    void eachFileHasAKind() {
        Map<String, Object> monthly = body(read(attach("11 月の報告", lead), "$.id"), "11 月の報告", "STAFF", List.of(), null);
        monthly.put("kind", "MONTHLY_REPORT");
        assertThat(post(files, monthly, lead))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .isLenientlyEqualTo("{\"kind\": \"MONTHLY_REPORT\"}");
        Map<String, Object> manual = body(read(attach("手順書", lead), "$.id"), "手順書", "STAFF", List.of(), null);
        manual.put("kind", "MANUAL");
        assertThat(post(files, manual, lead)).hasStatus(HttpStatus.CREATED);

        assertThat(get(files, regular))
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(List.of(
                        Map.of("title", "手順書", "kind", "MANUAL"),
                        Map.of("title", "11 月の報告", "kind", "MONTHLY_REPORT"))));

        Map<String, Object> unknown = body(read(attach("週報", lead), "$.id"), "週報", "STAFF", List.of(), null);
        unknown.put("kind", "WEEKLY_REPORT");
        assertThat(post(files, unknown, lead)).hasStatus(HttpStatus.BAD_REQUEST);
        unknown.remove("kind");
        assertThat(post(files, unknown, lead)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private String publish(String fileName, String type, byte[] content) {
        String attachment = read(
                mvc.post()
                        .uri("/api/attachments")
                        .multipart()
                        .file(new MockMultipartFile("file", fileName, type, content))
                        .with(lead)
                        .with(csrf())
                        .exchange(),
                "$.id");
        return read(post(files, body(attachment, fileName, "CUSTOMERS", List.of(organizationA), null), lead), "$.id");
    }

    private MvcTestResult upload(
            String title,
            String audience,
            List<String> organizations,
            @Nullable String expiresAt,
            RequestPostProcessor as) {
        String attachment = read(attach(title, as), "$.id");
        return post(files, body(attachment, title, audience, organizations, expiresAt), as);
    }

    private static Map<String, Object> body(
            String attachment, String title, String audience, List<String> organizations, @Nullable String expiresAt) {
        Map<String, Object> body = new HashMap<>();
        body.put("attachmentId", attachment);
        body.put("title", title);
        body.put("audience", audience);
        body.put(
                "customers",
                organizations.stream()
                        .map(id -> Map.of("kind", "ORGANIZATION", "id", id))
                        .toList());
        body.put("expiresAt", expiresAt);
        body.put("kind", "OTHER");
        return body;
    }

    private MvcTestResult attach(String title, RequestPostProcessor as) {
        return mvc.post()
                .uri("/api/attachments")
                .multipart()
                .file(new MockMultipartFile(
                        "file", title + ".txt", "text/plain", (title + "の中身").getBytes(StandardCharsets.UTF_8)))
                .with(as)
                .with(csrf())
                .exchange();
    }

    private String organization(String name, String member) {
        String id = read(post("/api/organizations", Map.of("name", name), admin), "$.id");
        assertThat(post("/api/organizations/" + id + "/members", Map.of("email", member), admin))
                .hasStatus(HttpStatus.CREATED);
        return id;
    }
}
