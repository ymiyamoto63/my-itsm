package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@Import(TestcontainersConfiguration.class)
@AutoConfigureMetrics
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
            "APP_BASE_URL=https://support.example.com/",
            "APP_INBOUND_MAIL_TOKEN=production-inbound-mail-token",
            "APP_MAIL_FROM=Support <support@example.com>",
            "MAIL_HOST=smtp.example.com",
            "MAIL_SMTP_AUTH=false",
            "MAIL_STARTTLS_REQUIRED=false",
            "MANAGEMENT_PORT=0",
            "app.automation.schedule=-",
            "app.alert.escalation-schedule=-",
            "app.mail.retry-schedule=-",
            "app.automation.webhooks.retry-schedule=-",
            "app.monthly-report.schedule=-",
            "app.recurring-work.schedule=-",
            "app.digest.schedule=-",
            "app.retention.schedule=-"
        })
@ActiveProfiles("prod")
class ProductionProfileTest {

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @LocalManagementPort
    private int managementPort;

    @Autowired
    private ApplicationContext context;

    @Test
    void noScheduledJobRunsDuringTheTests() {
        assertThat(SchedulingPoolTest.cronsOf(context)).isNotEmpty().containsOnly("-");
    }

    @Test
    void metricsAreServedOnlyOnTheManagementPort() throws IOException, InterruptedException {
        HttpResponse<String> management = get(managementPort, "/actuator/prometheus", "http");
        HttpResponse<String> application = get(port, "/actuator/prometheus", "http");

        assertThat(management.statusCode()).isEqualTo(200);
        assertThat(management.body()).contains("jvm_memory_used_bytes", "process_uptime_seconds");
        assertThat(application.statusCode()).isNotEqualTo(200);
    }

    @Test
    void theApplicationPortAnswersTheProbesWithoutDetails() throws IOException, InterruptedException {
        HttpResponse<String> readiness = get(port, "/readyz", "http");
        HttpResponse<String> liveness = get(port, "/livez", "http");

        assertThat(readiness.statusCode()).isEqualTo(200);
        assertThat(readiness.body()).isEqualTo("{\"status\":\"UP\"}");
        assertThat(liveness.statusCode()).isEqualTo(200);
    }

    @Test
    void requestsThatCameOverHttpsAskBrowsersToKeepUsingHttps() throws IOException, InterruptedException {
        HttpResponse<String> overHttps = get(port, "/api/auth/me", "https");
        HttpResponse<String> overHttp = get(port, "/api/auth/me", "http");

        assertThat(overHttps.headers().firstValue("Strict-Transport-Security"))
                .hasValueSatisfying(value -> assertThat(value).contains("max-age="));
        assertThat(overHttp.headers().firstValue("Strict-Transport-Security")).isEmpty();
    }

    @Test
    void sessionCookiesAreSentOnlyOverHttps() throws IOException, InterruptedException {
        HttpResponse<String> response = get(port, "/api/auth/me", "https");

        assertThat(response.headers().allValues("Set-Cookie"))
                .filteredOn(cookie -> cookie.startsWith("XSRF-TOKEN=") || cookie.startsWith("JSESSIONID="))
                .isNotEmpty()
                .allSatisfy(cookie -> assertThat(cookie).containsIgnoringCase("Secure"));
    }

    private HttpResponse<String> get(int target, String path, String forwardedProto)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + target + path))
                .header("X-Forwarded-Proto", forwardedProto)
                .GET()
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
