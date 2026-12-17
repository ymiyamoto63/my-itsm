package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class StaffInquiryApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String itServiceKey = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("inquiry.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("inquiry.agent@example.com", "担当者", "AGENT");
        alice = signedIn("inquiry.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = "INQ" + KEYS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "問い合わせ", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R72-1-1", value = "管理者とエージェントはインシデントとサービス要求の依頼を自分では出せず、問題と変更の依頼は出せ、お客様はインシデントとサービス要求の依頼を出せる")
    void staffRaiseOnlyProblemsAndChanges() {
        String incident = type("障害", "INCIDENT");
        String question = type("相談", "SERVICE_REQUEST");
        String problem = type("問題", "PROBLEM");
        String change = type("変更", "CHANGE");

        for (RequestPostProcessor staff : List.of(agent, admin)) {
            assertThat(submit(incident, staff)).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(submit(question, staff)).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(submit(problem, staff)).hasStatus(HttpStatus.CREATED);
            assertThat(submit(change, staff)).hasStatus(HttpStatus.CREATED);
        }
        assertThat(submit(incident, alice)).hasStatus(HttpStatus.CREATED);
        assertThat(submit(question, alice)).hasStatus(HttpStatus.CREATED);
    }

    private String type(String name, String category) {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/request-types",
                Map.of("name", name, "description", "", "workCategory", category, "fields", List.of()),
                admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private MvcTestResult submit(String typeId, RequestPostProcessor as) {
        return post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "自分の相談", "details", "", "answers", Map.of()),
                as);
    }
}
