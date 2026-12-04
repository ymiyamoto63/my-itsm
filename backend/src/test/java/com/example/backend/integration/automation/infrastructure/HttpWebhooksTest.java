package com.example.backend.integration.automation.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.integration.automation.domain.WebhookEvent;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.Priority;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class HttpWebhooksTest {

    private static final WebhookEvent EVENT = new WebhookEvent(
            "連携",
            Trigger.STATUS_CHANGED,
            "IT-1",
            "PC が動かない",
            "対応中",
            StatusCategory.IN_PROGRESS,
            Priority.MEDIUM,
            "アリス",
            null,
            URI.create("https://desk.example.com/queue/IT-1"),
            Instant.EPOCH);

    private final HttpWebhooks webhooks = new HttpWebhooks(JsonMapper.builder().build());
    private HttpServer server;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        answer("/ok", 200);
        answer("/accepted", 299);
        answer("/moved", 302);
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void anyTwoHundredAnswerIsASuccess() {
        assertThatCode(() -> webhooks.post(url("/ok"), EVENT)).doesNotThrowAnyException();
        assertThatCode(() -> webhooks.post(url("/accepted"), EVENT)).doesNotThrowAnyException();
    }

    @Test
    void redirectsAreNotFollowedAndOtherAnswersFail() {
        assertThatThrownBy(() -> webhooks.post(url("/moved"), EVENT)).hasMessageContaining("answered 302");
    }

    @Test
    void unreachableWebhooksFail() {
        URI closed = url("/ok");
        server.stop(0);
        assertThatThrownBy(() -> webhooks.post(closed, EVENT)).hasMessageContaining("could not be reached");
    }

    @Test
    void anInterruptedCallFailsAndKeepsTheThreadInterrupted() {
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> webhooks.post(url("/ok"), EVENT)).hasMessageContaining("was interrupted");
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    private void answer(String path, int status) {
        server.createContext(path, exchange -> {
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        });
    }

    private URI url(String path) {
        return URI.create("http://localhost:" + server.getAddress().getPort() + path);
    }
}
