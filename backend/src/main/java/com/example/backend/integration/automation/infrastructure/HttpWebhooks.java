package com.example.backend.integration.automation.infrastructure;

import com.example.backend.integration.automation.application.Webhooks;
import java.io.IOException;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
class HttpWebhooks implements Webhooks {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final JsonMapper json;
    private final boolean internalAddressesAllowed;
    private final boolean plainHttpAllowed;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    HttpWebhooks(
            JsonMapper json,
            @Value("${app.automation.webhooks.internal-addresses-allowed:false}") boolean internalAddressesAllowed,
            @Value("${app.automation.webhooks.plain-http-allowed:false}") boolean plainHttpAllowed) {
        this.json = json;
        this.internalAddressesAllowed = internalAddressesAllowed;
        this.plainHttpAllowed = plainHttpAllowed;
    }

    @Override
    public boolean accepts(URI url) {
        return plainHttpAllowed || "https".equals(url.getScheme());
    }

    @Override
    public void post(URI url, Object payload) {
        if (!accepts(url)) {
            throw new WebhookFailedException("the webhook " + url + " is not https", null);
        }
        if (!internalAddressesAllowed && pointsInside(url)) {
            throw new WebhookFailedException("the webhook " + url + " points to an internal address", null);
        }
        HttpRequest request = HttpRequest.newBuilder(url)
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)))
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

    private static boolean pointsInside(URI url) {
        try {
            return Arrays.stream(InetAddress.getAllByName(url.getHost())).anyMatch(HttpWebhooks::isInternal);
        } catch (UnknownHostException unknown) {
            throw new WebhookFailedException("the webhook " + url + " could not be reached", unknown);
        }
    }

    static boolean isInternal(InetAddress address) {
        byte[] bytes = address.getAddress();
        boolean uniqueLocal = address instanceof Inet6Address && (bytes[0] & 0xFE) == 0xFC;
        boolean sharedAddressSpace = bytes.length == 4 && bytes[0] == 100 && (bytes[1] & 0xC0) == 64;
        return address.isLoopbackAddress()
                || address.isAnyLocalAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()
                || uniqueLocal
                || sharedAddressSpace;
    }

    static final class WebhookFailedException extends RuntimeException {

        WebhookFailedException(String message, @Nullable Throwable cause) {
            super(message, cause);
        }
    }
}
