package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;

import com.example.backend.ApiTest;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockAsyncContext;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class RequestUpdatesApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private RequestPostProcessor bob;
    private String supportDeskKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        RequestPostProcessor admin = signedIn("updates.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("updates.agent@example.com", "担当者", "AGENT");
        alice = signedIn("updates.alice@example.com", "アリス", "CUSTOMER");
        bob = signedIn("updates.bob@example.com", "ボブ", "CUSTOMER");

        supportDeskKey = "U" + KEYS.incrementAndGet() + "U";
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "更新", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult type = post(
                "/api/support-desks/" + supportDeskKey + "/request-types",
                Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                admin);
        assertThat(type).hasStatus(HttpStatus.CREATED);
        typeId = read(type, "$.id");
    }

    @Test
    void staffAndTheReporterHearAboutNewRequests() {
        MvcTestResult agentStream = watch(agent);
        MvcTestResult aliceStream = watch(alice);
        MvcTestResult bobStream = watch(bob);

        String key = submit();

        assertThat(changes(agentStream)).containsExactly(key);
        assertThat(changes(aliceStream)).containsExactly(key);
        assertThat(changes(bobStream)).isEmpty();
    }

    @Test
    void theReporterHearsOnlyAboutChangesTheyCanSee() {
        String key = submit();
        MvcTestResult agentStream = watch(agent);
        MvcTestResult aliceStream = watch(alice);

        assertThat(comment(key, "社内メモ", true)).hasStatus(HttpStatus.CREATED);
        assertThat(comment(key, "確認します", false)).hasStatus(HttpStatus.CREATED);

        assertThat(changes(agentStream)).containsExactly(key, key);
        assertThat(changes(aliceStream)).containsExactly(key);
    }

    @Test
    void streamsEndQuietlyWhenTheyTimeOut() throws IOException {
        MvcTestResult stream = watch(agent);

        MockAsyncContext async = asyncContextOf(stream);
        for (AsyncListener listener : List.copyOf(async.getListeners())) {
            listener.onTimeout(new AsyncEvent(async));
        }

        assertThat(stream.getMvcResult().getAsyncResult()).isNull();
        assertThat(mvc.perform(asyncDispatch(stream.getMvcResult()))).hasStatusOk();
    }

    @Test
    void closedStreamsDoNotBreakTheChangeThatWouldNotifyThem() {
        MvcTestResult stream = watch(agent);
        asyncContextOf(stream).complete();

        submit();
        submit();

        assertThat(changes(stream)).isEmpty();
    }

    private MvcTestResult watch(RequestPostProcessor as) {
        MvcTestResult stream = mvc.get().uri("/api/updates").with(as).asyncExchange();
        assertThat(stream.getRequest().isAsyncStarted()).isTrue();
        return stream;
    }

    private static MockAsyncContext asyncContextOf(MvcTestResult stream) {
        return (MockAsyncContext) Objects.requireNonNull(stream.getRequest().getAsyncContext());
    }

    private static List<String> changes(MvcTestResult stream) {
        String body = new String(stream.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        return body.lines()
                .filter(line -> line.startsWith("data:"))
                .map(line -> line.substring("data:".length()).strip())
                .toList();
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/support-desks/" + supportDeskKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "PC が動かない", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private MvcTestResult comment(String key, String body, boolean internal) {
        return post("/api/requests/" + key + "/comments", Map.of("body", body, "internal", internal), agent);
    }
}
