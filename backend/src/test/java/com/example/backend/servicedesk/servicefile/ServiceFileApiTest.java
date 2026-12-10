package com.example.backend.servicedesk.servicefile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
    void anUploadedFileIsUsedOnlyOnce() {
        String attachment = read(attach("一度だけ", lead), "$.id");

        assertThat(post(files, body(attachment, "一度だけ", "STAFF", List.of(), null), lead))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post(files, body(attachment, "二度目", "STAFF", List.of(), null), lead))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void theFileApprovalReplacesTheApprovalAskedOnArrival() {
        askForApprovalOnArrival(itServiceKey, List.of(otherLeadEmail), admin);

        String request =
                read(upload("到着時の承認", "CUSTOMERS", List.of(organizationA), null, regular), "$.approvalRequest");

        assertThat(readAll(get("/api/requests/" + request, lead), "$.approval.approvers[*].displayName"))
                .containsExactlyInAnyOrder("責任者", "もう一人の責任者");
    }

    @Test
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
    void aServiceWithoutAChangeRequestTypeCannotTakeFilesThatNeedApproval() {
        jdbc.sql("DELETE FROM request_types t USING services s WHERE s.id = t.service_id AND s.key = :key")
                .param("key", itServiceKey)
                .update();

        assertThat(upload("全員向け", "CONTRACTED", List.of(), null, lead)).hasStatus(HttpStatus.CONFLICT);
        assertThat(readAll(get(files, lead), "$[*].title")).isEmpty();
    }

    @Test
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
    void theUploaderAndLeadsDeleteFiles() {
        String byRegular = read(upload("社員の", "STAFF", List.of(), null, regular), "$.id");
        String byLead = read(upload("責任者の", "STAFF", List.of(), null, lead), "$.id");

        assertThat(delete(files + "/" + byLead, regular)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(files + "/" + byRegular, regular)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete(files + "/" + byLead, otherLead)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete(files + "/" + byLead, otherLead)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(files, lead), "$[*].title")).isEmpty();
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
