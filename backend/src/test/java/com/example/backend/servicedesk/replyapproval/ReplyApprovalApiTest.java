package com.example.backend.servicedesk.replyapproval;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.request.application.RequestActivities;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.ActivityId;
import com.example.backend.servicedesk.request.domain.ReplyReview;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ReplyApprovalApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    @Autowired
    private RequestActivities activities;

    private RequestPostProcessor admin;
    private RequestPostProcessor author;
    private RequestPostProcessor approver;
    private RequestPostProcessor contractor;
    private RequestPostProcessor reporter;
    private String authorEmail = "";
    private String approverEmail = "";
    private String reporterEmail = "";
    private String itServiceKey = "";
    private String typeId = "";
    private UUID department = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        authorEmail = "reply" + run + ".author@example.com";
        approverEmail = "reply" + run + ".approver@example.com";
        reporterEmail = "reply" + run + ".reporter@example.com";
        admin = signedIn("reply.admin@example.com", "管理者", "ADMIN");
        author = signedIn(authorEmail, "書いた人", "AGENT");
        approver = signedIn(approverEmail, "確かめる人", "AGENT");
        contractor = signedIn("reply" + run + ".contractor@example.com", "委託の人", "AGENT");
        reporter = signedIn(reporterEmail, "お客様", "CUSTOMER");
        itServiceKey = "RVW" + run;
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "回答の承認", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "質問", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        department = UUID.fromString(departmentPathOf(itServiceKey).substring("/api/departments/".length()));
        jdbc.sql("DELETE FROM department_members WHERE department_id = :department")
                .param("department", department)
                .update();
        member(authorEmail, "REGULAR");
        member(approverEmail, "REGULAR");
        member("reply" + run + ".contractor@example.com", "CONTRACT");
        assertThat(needApproval(true)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-64", value = "回答の承認がオンのサービスでは、担当者の回答は承認されるまでお客様に見えずメールも届かず、承認する人にメールで頼む")
    void aReplyWaitsForApprovalBeforeTheCustomerSeesIt() {
        String key = submit();

        MvcTestResult held = comment(key, "再起動してください", false, author);

        assertThat(held).hasStatus(HttpStatus.CREATED);
        assertThat(read(held, "$.change.review.state")).isEqualTo("PENDING");
        assertThat(readAll(get("/api/requests/" + key + "/activity", reporter), "$[*].change.body"))
                .isEmpty();
        assertThat(mailpit.receivedBy(approverEmail))
                .extracting(ReceivedMail::subject)
                .contains("[" + key + "] 回答の承認をお願いします: VPN につながらない");
        assertThat(comment(key, "社内のメモ", true, author)).hasStatus(HttpStatus.CREATED);
        assertThat(get("/api/reply-approvals", approver))
                .bodyJson()
                .isLenientlyEqualTo("[{\"requestKey\":\"" + key + "\",\"author\":\"書いた人\",\"body\":\"再起動してください\"}]");
        assertThat(readAll(get("/api/reply-approvals", author), "$[*].requestKey"))
                .isEmpty();
        assertThat(readAll(get("/api/reply-approvals", contractor), "$[*].requestKey"))
                .isEmpty();
        assertThat(mailpit.receivedBy(reporterEmail))
                .extracting(ReceivedMail::text)
                .noneMatch(text -> text.contains("再起動してください"));

        String updatedBefore = read(get("/api/requests/" + key, author), "$.updatedAt");

        assertThat(decide(key, read(held, "$.change.id"), "APPROVED", null, approver))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(read(get("/api/requests/" + key, author), "$.updatedAt")).isNotEqualTo(updatedBefore);
        assertThat(activities.decideReply(
                        new ActivityId(UUID.fromString(read(held, "$.change.id"))),
                        null,
                        ReplyReview.declinedBy(
                                new Participant(new UserId(UUID.fromString(idOf(approverEmail))), "確かめる人"), "遅い"),
                        Instant.now()))
                .isFalse();

        MvcTestResult staffView = get("/api/requests/" + key + "/activity", author);
        assertThat(readAll(staffView, "$[?(@.change.type == 'COMMENTED')].change.review.state"))
                .containsExactly("APPROVED");
        assertThat(readAll(staffView, "$[?(@.change.type == 'COMMENTED')].change.review.reviewer.displayName"))
                .containsExactly("確かめる人");
        MvcTestResult seen = get("/api/requests/" + key + "/activity", reporter);
        assertThat(readAll(seen, "$[*].change.body")).containsExactly("再起動してください");
        assertThat(readAll(seen, "$[*].actor.displayName")).containsExactly("書いた人");
        assertThat(readAll(seen, "$[*].change.review")).containsOnlyNulls();
        assertThat(mailpit.receivedBy(reporterEmail))
                .extracting(ReceivedMail::text)
                .anyMatch(text -> text.contains("再起動してください"));
        assertThat(readAll(get("/api/reply-approvals", approver), "$[*].requestKey"))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-65", value = "回答の却下には理由が要り、却下した回答は書いた人にメールで戻り、直すともう一度承認を求める")
    void aDeclinedReplyGoesBackToItsAuthorAndAnEditAsksAgain() {
        String key = submit();
        String id = read(comment(key, "わかりません", false, author), "$.change.id");

        assertThat(decide(key, id, "DECLINED", null, approver)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(decide(key, id, "DECLINED", "手順を書いてください", approver)).hasStatus(HttpStatus.NO_CONTENT);

        MvcTestResult staffView = get("/api/requests/" + key + "/activity", author);
        assertThat(readAll(staffView, "$[?(@.change.type == 'COMMENTED')].change.review.state"))
                .containsExactly("DECLINED");
        assertThat(readAll(staffView, "$[?(@.change.type == 'COMMENTED')].change.review.declineReason"))
                .containsExactly("手順を書いてください");
        assertThat(mailpit.receivedBy(authorEmail))
                .extracting(ReceivedMail::subject)
                .contains("[" + key + "] 回答が却下されました: VPN につながらない");
        assertThat(readAll(get("/api/requests/" + key + "/activity", reporter), "$[*].change.body"))
                .isEmpty();
        assertThat(readAll(get("/api/reply-approvals", approver), "$[*].requestKey"))
                .isEmpty();

        assertThat(put("/api/requests/" + key + "/comments/" + id, Map.of("body", "設定を確かめてください"), author))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(readAll(get("/api/reply-approvals", approver), "$[*].body")).containsExactly("設定を確かめてください");
        assertThat(decide(key, id, "APPROVED", null, approver)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(put("/api/requests/" + key + "/comments/" + id, Map.of("body", "あとから直す"), author))
                .hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    @Requirement(id = "I11", value = "承認された回答は、承認者が見たときの本文のままで、承認のあとに書き換わらない")
    void anApproverApprovesOnlyTheReplyAsTheySawIt() {
        String key = submit();
        String id = read(comment(key, "再起動してください", false, author), "$.change.id");
        String seen = editedAtOf(key, id);
        assertThat(put("/api/requests/" + key + "/comments/" + id, Map.of("body", "初期化してください"), author))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(decideSeen(key, id, "APPROVED", null, seen, approver)).hasStatus(HttpStatus.CONFLICT);

        assertThat(reviewOf(key, id)).isEqualTo("PENDING");
        assertThat(mailpit.receivedBy(reporterEmail))
                .extracting(ReceivedMail::text)
                .noneMatch(text -> text.contains("初期化してください"));
        assertThat(decide(key, id, "APPROVED", null, approver)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get("/api/requests/" + key + "/activity", reporter), "$[*].change.body"))
                .containsExactly("初期化してください");
    }

    @Test
    @Requirement(id = "I11")
    void anEditMadeFromAStaleViewDoesNotUndoAnApproval() {
        String key = submit();
        String id = read(comment(key, "再起動してください", false, author), "$.change.id");
        ActivityId activity = new ActivityId(UUID.fromString(id));
        ActivityChange.Commented before = (ActivityChange.Commented)
                activities.find(requestIdOf(key), activity).orElseThrow().change();

        assertThat(decide(key, id, "APPROVED", null, approver)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(activities.replaceComment(activity, before, before.edited("あとから直す", Instant.now())))
                .isFalse();
        assertThat(reviewOf(key, id)).isEqualTo("APPROVED");
        assertThat(readAll(get("/api/requests/" + key + "/activity", reporter), "$[*].change.body"))
                .containsExactly("再起動してください");
    }

    @Test
    void approvingAndEditingAtOnceLeaveTheApprovedReplyAsSeen() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String key = submit();
            String id = read(comment(key, "再起動してください", false, author), "$.change.id");
            String seen = editedAtOf(key, id);

            List<Integer> statuses = atOnce(
                    () -> decideSeen(key, id, "APPROVED", null, seen, approver),
                    () -> put("/api/requests/" + key + "/comments/" + id, Map.of("body", "初期化してください"), author));

            assertThat(statuses).containsExactlyInAnyOrder(204, 409);
            if (statuses.getFirst() == 204) {
                assertThat(reviewOf(key, id)).isEqualTo("APPROVED");
                assertThat(readAll(get("/api/requests/" + key + "/activity", reporter), "$[*].change.body"))
                        .containsExactly("再起動してください");
            } else {
                assertThat(reviewOf(key, id)).isEqualTo("PENDING");
            }
        }
    }

    @Test
    @Requirement(id = "R69-0-66", value = "回答を承認できるのは主管部の責任者と社員のうち書いた本人以外で、派遣・外部委託の所属者・管理者・お客様は承認できない")
    void onlyAnotherLeadOrRegularMemberOfTheDepartmentDecides() {
        String key = submit();
        String id = read(comment(key, "確認します", false, author), "$.change.id");

        assertThat(decide(key, id, "APPROVED", null, author)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(decide(key, id, "APPROVED", null, contractor)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(decide(key, id, "APPROVED", null, reporter)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(decide(key, id, "APPROVED", null, admin)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(decide(key, id, "APPROVED", null, approver)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(decide(key, id, "DECLINED", "遅い", approver)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-67", value = "社内メモとお客様の返信は、回答の承認を待たずに届く")
    void internalNotesAndCustomerRepliesNeedNoApproval() {
        String key = submit();

        assertThat(read(comment(key, "社内のメモ", true, author), "$.change.review")).isNull();
        assertThat(post("/api/requests/" + key + "/replies", Map.of("body", "追記です"), reporter))
                .hasStatus(HttpStatus.CREATED);
        assertThat(readAll(get("/api/requests/" + key + "/activity", reporter), "$[*].change.body"))
                .containsExactly("追記です");
    }

    @Test
    @Requirement(id = "R69-0-68", value = "書いた本人のほかに回答を承認できる人がいなければ、担当者は回答を送れず、メールで来た回答も取り込まない")
    void aReplyIsRefusedWhenNoOneElseCanApproveIt() {
        String key = submit();
        jdbc.sql(
                        "UPDATE department_members SET role = 'CONTRACT' WHERE department_id = :department AND user_id = :user")
                .param("department", department)
                .param("user", UUID.fromString(idOf(approverEmail)))
                .update();

        assertThat(comment(key, "送れない", false, author)).hasStatus(HttpStatus.CONFLICT);
        assertThat(comment(key, "社内のメモは書ける", true, author)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-69", value = "回答の承認をオフにすると担当者の回答はすぐ届き、この設定はお客様には見せない")
    void turningTheSettingOffSendsRepliesAtOnce() {
        String key = submit();
        assertThat(get("/api/services/" + itServiceKey, author))
                .bodyJson()
                .extractingPath("$.repliesNeedApproval")
                .isEqualTo(true);
        assertThat(get("/api/services/" + itServiceKey, reporter))
                .bodyJson()
                .extractingPath("$.repliesNeedApproval")
                .isEqualTo(false);

        assertThat(needApproval(false)).hasStatusOk();

        assertThat(read(comment(key, "すぐ届く", false, author), "$.change.review")).isNull();
        assertThat(readAll(get("/api/requests/" + key + "/activity", reporter), "$[*].change.body"))
                .containsExactly("すぐ届く");
    }

    @Test
    @Requirement(id = "R69-0-68")
    void aStaffReplyByMailWaitsForApprovalAndIsIgnoredWhenNoOneElseCanApprove() {
        String address = "reply" + RUNS.get() + "@mail.test";
        assertThat(put(
                        "/api/services/" + itServiceKey + "/email-channel",
                        Map.of("address", address, "requestTypeId", typeId),
                        admin))
                .hasStatusOk();
        String key = submit();

        assertThat(read(receive(mail(authorEmail, address, key, "メールで答えます")), "$.outcome"))
                .isEqualTo("COMMENTED");
        assertThat(readAll(get("/api/reply-approvals", approver), "$[*].body")).containsExactly("メールで答えます");
        assertThat(readAll(get("/api/requests/" + key + "/activity", reporter), "$[*].change.body"))
                .isEmpty();

        jdbc.sql(
                        "UPDATE department_members SET role = 'CONTRACT' WHERE department_id = :department AND user_id = :user")
                .param("department", department)
                .param("user", UUID.fromString(idOf(approverEmail)))
                .update();

        assertThat(read(receive(mail(authorEmail, address, key, "もう一度")), "$.outcome"))
                .isEqualTo("NO_APPROVER");
        assertThat(read(receive(mail(reporterEmail, address, key, "お客様の追記")), "$.outcome"))
                .isEqualTo("COMMENTED");
        assertThat(readAll(get("/api/requests/" + key + "/activity", reporter), "$[*].change.body"))
                .containsExactly("お客様の追記");
    }

    private MvcTestResult receive(String raw) {
        return mvc.post()
                .uri("/api/inbound-mail")
                .header("Authorization", "Bearer " + INBOUND_MAIL_TOKEN)
                .contentType("message/rfc822")
                .content(raw.getBytes(StandardCharsets.UTF_8))
                .exchange();
    }

    private static String mail(String from, String to, String key, String text) {
        return DMARC_PASSED
                + "Message-ID: <" + UUID.randomUUID() + "@mail.example>\r\n"
                + "From: Sender <" + from + ">\r\n"
                + "To: Help <" + to + ">\r\n"
                + "Subject: Re: [" + key + "] VPN\r\n"
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: text/plain; charset=UTF-8\r\n"
                + "Content-Transfer-Encoding: base64\r\n\r\n"
                + Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8)) + "\r\n";
    }

    private void member(String email, String role) {
        jdbc.sql("""
                        INSERT INTO department_members (department_id, user_id, role)
                        SELECT :department, id, :role FROM users WHERE email = :email
                        """)
                .param("department", department)
                .param("role", role)
                .param("email", email)
                .update();
    }

    private MvcTestResult needApproval(boolean on) {
        return put(
                "/api/services/" + itServiceKey,
                Map.of("name", "回答の承認", "description", "", "repliesNeedApproval", on),
                admin);
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "VPN につながらない", "details", "", "answers", Map.of()),
                reporter);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private MvcTestResult comment(String key, String body, boolean internal, RequestPostProcessor as) {
        return post("/api/requests/" + key + "/comments", Map.of("body", body, "internal", internal), as);
    }

    private MvcTestResult decide(
            String key, String id, String decision, @Nullable String reason, RequestPostProcessor as) {
        return decideSeen(key, id, decision, reason, editedAtOf(key, id), as);
    }

    private MvcTestResult decideSeen(
            String key,
            String id,
            String decision,
            @Nullable String reason,
            @Nullable String seenEditedAt,
            RequestPostProcessor as) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("decision", decision);
        body.put("reason", reason);
        body.put("editedAt", seenEditedAt);
        return post("/api/requests/" + key + "/comments/" + id + "/approval", body, as);
    }

    private @Nullable String editedAtOf(String key, String id) {
        List<String> found = readAll(
                get("/api/requests/" + key + "/activity", admin), "$[?(@.change.id == '" + id + "')].change.editedAt");
        return found.isEmpty() ? null : found.getFirst();
    }

    private RequestId requestIdOf(String key) {
        return new RequestId(jdbc.sql("""
                        SELECT r.id FROM service_requests r JOIN services s ON s.id = r.service_id
                        WHERE s.key || '-' || r.number = :key
                        """).param("key", key).query(UUID.class).single());
    }

    private String reviewOf(String key, String id) {
        return readAll(
                        get("/api/requests/" + key + "/activity", admin),
                        "$[?(@.change.id == '" + id + "')].change.review.state")
                .getFirst()
                .toString();
    }
}
