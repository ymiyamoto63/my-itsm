package com.example.backend.servicedesk.replyapproval;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.request.application.RequestActivities;
import com.example.backend.servicedesk.request.domain.ActivityId;
import com.example.backend.servicedesk.request.domain.ReplyReview;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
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
    void internalNotesAndCustomerRepliesNeedNoApproval() {
        String key = submit();

        assertThat(read(comment(key, "社内のメモ", true, author), "$.change.review")).isNull();
        assertThat(post("/api/requests/" + key + "/replies", Map.of("body", "追記です"), reporter))
                .hasStatus(HttpStatus.CREATED);
        assertThat(readAll(get("/api/requests/" + key + "/activity", reporter), "$[*].change.body"))
                .containsExactly("追記です");
    }

    @Test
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
        Map<String, Object> body =
                reason == null ? Map.of("decision", decision) : Map.of("decision", decision, "reason", reason);
        return post("/api/requests/" + key + "/comments/" + id + "/approval", body, as);
    }
}
