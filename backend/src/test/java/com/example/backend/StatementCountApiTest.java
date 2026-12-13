package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@Import(StatementCounter.class)
class StatementCountApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();
    private static final int FEW = 2;
    private static final int MANY = 12;

    @Autowired
    private StatementCounter counter;

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor customer;
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void createAService() {
        admin = signedIn("count.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("count.agent@example.com", "担当者", "AGENT");
        itServiceKey = "SC" + KEYS.incrementAndGet() + "X";
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "件数", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult type = post(
                "/api/services/" + itServiceKey + "/request-types",
                Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                admin);
        assertThat(type).hasStatus(HttpStatus.CREATED);
        typeId = read(type, "$.id");
        customer = signedIn("count.customer" + KEYS.get() + "@example.com", "お客様", "CUSTOMER");
    }

    @Test
    void theQueueReadsTheSameNumberOfStatementsForFewAndManyRequests() {
        submit(FEW);
        int few = statementsFor(() -> get("/api/queue?status=WAITING_FOR_SUPPORT", agent));
        submit(MANY - FEW);
        int many = statementsFor(() -> get("/api/queue?status=WAITING_FOR_SUPPORT", agent));

        assertThat(many)
                .as("statements for the queue with %d and %d more requests", FEW, MANY - FEW)
                .isEqualTo(few);
    }

    @Test
    void myRequestsReadTheSameNumberOfStatementsForFewAndManyRequests() {
        submit(FEW);
        int few = statementsFor(() -> get("/api/requests/mine", customer));
        submit(MANY - FEW);
        int many = statementsFor(() -> get("/api/requests/mine", customer));

        assertThat(many).isEqualTo(few);
    }

    @Test
    void theHistoryOfARequestReadsTheSameNumberOfStatementsForFewAndManyComments() {
        String key = submit(1).getFirst();
        comment(key, FEW);
        int few = statementsFor(() -> get("/api/requests/" + key + "/activity", agent));
        comment(key, MANY - FEW);
        int many = statementsFor(() -> get("/api/requests/" + key + "/activity", agent));

        assertThat(many).isEqualTo(few);
    }

    private int statementsFor(Supplier<MvcTestResult> request) {
        mailpit.awaitTheDispatch();
        StatementCounter.Counted<MvcTestResult> counted = counter.count(request);
        assertThat(counted.result()).hasStatusOk();
        assertThat(counted.statements())
                .as("the counter sees the statements of the request")
                .isPositive();
        return counted.statements();
    }

    private List<String> submit(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> {
                    MvcTestResult created = post(
                            "/api/services/" + itServiceKey + "/requests",
                            Map.of("requestTypeId", typeId, "summary", "依頼 " + i, "details", "", "answers", Map.of()),
                            customer);
                    assertThat(created).hasStatus(HttpStatus.CREATED);
                    return read(created, "$.key");
                })
                .toList();
    }

    private void comment(String key, int count) {
        for (int i = 0; i < count; i++) {
            assertThat(post(
                            "/api/requests/" + key + "/comments",
                            Map.of("body", "メモ " + i, "internal", i % 2 == 0),
                            agent))
                    .hasStatus(HttpStatus.CREATED);
        }
    }
}
