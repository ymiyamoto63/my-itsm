package com.example.backend.automation.infrastructure;

import com.example.backend.automation.application.Webhooks;
import com.example.backend.automation.domain.WebhookEvent;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
class HttpWebhooks implements Webhooks {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final JsonMapper json;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    HttpWebhooks(JsonMapper json) {
        this.json = json;
    }

    @Override
    public void post(URI url, WebhookEvent event) {
        HttpRequest request = HttpRequest.newBuilder(url)
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(event)))
                .build();
        int status;
        try {
            status =
                    client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (IOException failure) {
            throw new WebhookFailedException("the webhook " + url + " could not be reached", failure);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new WebhookFailedException("the webhook " + url + " was interrupted", interrupted);
        }
        if (status / 100 != 2) {
            throw new WebhookFailedException("the webhook " + url + " answered " + status, null);
        }
    }

    static final class WebhookFailedException extends RuntimeException {

        WebhookFailedException(String message, @Nullable Throwable cause) {
            super(message, cause);
        }
    }
}
