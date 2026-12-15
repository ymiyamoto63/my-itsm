package com.example.backend.integration.automation.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.integration.automation.domain.WebhookEvent;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.Priority;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.List;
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

    private final HttpWebhooks webhooks = new HttpWebhooks(JsonMapper.builder().build(), true, true);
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
    @Requirement(id = "R69-0-239")
    void anInternalAddressIsRefusedBeforeAnythingIsSent() {
        HttpWebhooks guarded = new HttpWebhooks(JsonMapper.builder().build(), false, true);

        assertThatThrownBy(() -> guarded.post(url("/ok"), EVENT)).hasMessageContaining("an internal address");
        assertThatThrownBy(() -> guarded.post(URI.create("http://no-such-host.invalid/hook"), EVENT))
                .hasMessageContaining("could not be reached");
        assertThatThrownBy(() -> guarded.post(URI.create("http://192.0.2.1:9/hook"), EVENT))
                .hasMessageContaining("could not be reached");
    }

    @Test
    @Requirement(id = "R69-0-239")
    void plainHttpIsRefusedUnlessAllowed() {
        HttpWebhooks httpsOnly = new HttpWebhooks(JsonMapper.builder().build(), true, false);

        assertThat(httpsOnly.accepts(URI.create("https://hooks.example.com/desk")))
                .isTrue();
        assertThat(httpsOnly.accepts(url("/ok"))).isFalse();
        assertThat(webhooks.accepts(url("/ok"))).isTrue();
        assertThatThrownBy(() -> httpsOnly.post(url("/ok"), EVENT)).hasMessageContaining("is not https");
    }

    @Test
    @Requirement(id = "R69-0-239")
    void privateLoopbackLinkLocalAndSharedAddressesCountAsInternal() throws UnknownHostException {
        for (String internal : List.of(
                "127.0.0.1",
                "::1",
                "0.0.0.0",
                "169.254.169.254",
                "fe80::1",
                "10.0.0.1",
                "172.16.0.1",
                "192.168.1.1",
                "224.0.0.1",
                "fd00::1",
                "fc00::1",
                "100.64.0.1",
                "100.127.255.255")) {
            assertThat(HttpWebhooks.isInternal(InetAddress.getByName(internal)))
                    .as(internal)
                    .isTrue();
        }
        for (String external : List.of(
                "93.184.216.34", "100.63.255.255", "100.128.0.1", "252.0.0.1", "2001:db8::1", "fbff::1", "6440::1")) {
            assertThat(HttpWebhooks.isInternal(InetAddress.getByName(external)))
                    .as(external)
                    .isFalse();
        }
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
