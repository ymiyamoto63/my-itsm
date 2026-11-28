package com.example.backend.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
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
    private String projectKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        agentEmail = "notify" + run + ".agent@example.com";
        customerEmail = "notify" + run + ".customer@example.com";
        admin = signedIn("notify.admin@example.com", "管理者", "ADMIN");
        agent = signedIn(agentEmail, "担当者", "AGENT");
        customer = signedIn(customerEmail, "アリス", "CUSTOMER");

        projectKey = "N" + run + "N";
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "通知", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/projects/" + projectKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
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
        assertThat(received).extracting(ReceivedMail::from).containsOnly("no-reply@my-jsm.example");
        assertThat(received).allSatisfy(mail -> assertThat(mail.replyTo()).isEmpty());
        assertThat(received.getLast().text())
                .contains("再起動してください")
                .contains("http://localhost:8080/requests/" + key)
                .doesNotContain("社内だけ");
    }

    @Test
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

    private String submit() {
        MvcTestResult created = post(
                "/api/projects/" + projectKey + "/requests",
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
