package com.example.backend.integration.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class NotificationApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor customer;
    private String agentEmail = "";
    private String customerEmail = "";
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        agentEmail = "notify" + run + ".agent@example.com";
        customerEmail = "notify" + run + ".customer@example.com";
        admin = signedIn("notify.admin@example.com", "管理者", "ADMIN");
        agent = signedIn(agentEmail, "担当者", "AGENT");
        customer = signedIn(customerEmail, "アリス", "CUSTOMER");

        itServiceKey = "N" + run + "N";
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "通知", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-259", value = "報告者と参加者には、受付と、ほかの人の公開の返信と状態の変更をメールで知らせ (解決では評価を頼む)、社内メモは知らせない")
    void customerIsToldTheRequestArrivedAndAboutReplies() {
        String key = submit();

        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "社内だけ", "internal", true), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "再起動してください", "internal", false), agent))
                .hasStatus(HttpStatus.CREATED);

        List<ReceivedMail> received = mailpit.receivedBy(customerEmail);
        assertThat(received)
                .extracting(ReceivedMail::subject)
                .containsExactly("[" + key + "] 依頼を受け付けました: PC が動かない", "[" + key + "] 担当者 さんから返信がありました");
        assertThat(received).extracting(ReceivedMail::from).containsOnly("no-reply@my-itsm.example");
        assertThat(received).allSatisfy(mail -> assertThat(mail.replyTo()).isEmpty());
        assertThat(received.getLast().text())
                .contains("再起動してください")
                .contains(SITE_URL + "requests/" + key)
                .doesNotContain("社内だけ");
    }

    @Test
    @Requirement(id = "R69-0-260", value = "担当者には、ほかの人に担当にされたときと、お客様が返信したときにメールで知らせる")
    void assigneeIsToldAboutTheAssignmentAndTheCustomersReplies() {
        String key = submit();

        assertThat(put("/api/requests/" + key + "/assignee", assignee(idOf(agentEmail)), admin))
                .hasStatusOk();
        assertThat(post("/api/requests/" + key + "/replies", Map.of("body", "まだ動きません"), customer))
                .hasStatus(HttpStatus.CREATED);

        assertThat(mailpit.receivedBy(agentEmail))
                .extracting(ReceivedMail::subject)
                .containsExactly("[" + key + "] 担当者になりました: PC が動かない", "[" + key + "] アリス さんから返信がありました");
    }

    @Test
    @Requirement(id = "R69-0-263", value = "管理者とサービスの主管部の責任者は、お客様への通知文をサービスと場面ごとに変え、送信を止め、既定の文面に戻せる")
    void anAdminRewordsOrTurnsOffWhatCustomersReceive() {
        String notices = "/api/services/" + itServiceKey + "/customer-notices";
        assertThat(readAll(get(notices, admin), "$[*].event"))
                .containsExactly("SUBMITTED", "REPLIED", "STATUS_CHANGED");
        assertThat(get(notices, admin))
                .bodyJson()
                .extractingPath("$[*].customized")
                .asArray()
                .containsOnly(false);

        MvcTestResult reworded = put(
                notices + "/SUBMITTED",
                Map.of("enabled", true, "subject", "受け付けました ({{summary}})", "body", "{{name}} 様\n{{link}}\n"),
                admin);
        assertThat(read(reworded, "$[0].subject")).isEqualTo("受け付けました ({{summary}})");
        assertThat(reworded)
                .bodyJson()
                .extractingPath("$[*].customized")
                .asArray()
                .containsExactly(true, false, false);
        assertThat(put(notices + "/REPLIED", Map.of("enabled", false, "subject", "返信", "body", "{{comment}}"), admin))
                .hasStatusOk();
        String key = submit();
        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "再起動してください", "internal", false), agent))
                .hasStatus(HttpStatus.CREATED);

        List<ReceivedMail> received = mailpit.receivedBy(customerEmail);
        assertThat(received).extracting(ReceivedMail::subject).containsExactly("[" + key + "] 受け付けました (PC が動かない)");
        assertThat(received.getFirst().text()).startsWith("アリス 様");

        assertThat(delete(notices + "/SUBMITTED", admin))
                .bodyJson()
                .extractingPath("$[*].customized")
                .asArray()
                .containsExactly(false, true, false);
        assertThat(read(get(notices, admin), "$[0].subject")).isEqualTo("依頼を受け付けました: {{summary}}");
    }

    @Test
    @Requirement(id = "R69-0-264", value = "担当者はお客様への通知文を見られるが、変えられない")
    void customerNoticesAreCheckedAndChangedByAdminsAndLeadsOnly() {
        String notices = "/api/services/" + itServiceKey + "/customer-notices";

        assertThat(put(notices + "/SUBMITTED", Map.of("enabled", true, "subject", "{{comment}}", "body", "本文"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(notices + "/SUBMITTED", Map.of("enabled", true, "subject", "件名"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(notices + "/UNKNOWN", Map.of("enabled", true, "subject", "件名", "body", "本文"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/services/NOPE/customer-notices", admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(notices, agent)).hasStatusOk();
        assertThat(delete(notices + "/SUBMITTED", agent)).hasStatus(HttpStatus.FORBIDDEN);
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "PC が動かない", "details", "", "answers", Map.of()),
                customer);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private static Map<String, @Nullable Object> assignee(@Nullable String id) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("assigneeId", id);
        return body;
    }
}
