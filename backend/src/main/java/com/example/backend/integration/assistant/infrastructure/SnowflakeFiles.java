package com.example.backend.integration.assistant.infrastructure;

import com.example.backend.integration.assistant.application.AssistantFiles;
import com.example.backend.integration.assistant.domain.SourceFileId;
import com.example.backend.platform.identity.domain.UserId;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class SnowflakeFiles implements AssistantFiles {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final int OK = 200;

    private final JsonMapper json;
    private final Clock clock;
    private final String account;
    private final String user;
    private final String privateKey;
    private final String role;
    private final String warehouse;
    private final String database;
    private final String url;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private @Nullable SnowflakeJwt jwt;

    SnowflakeFiles(
            JsonMapper json,
            Clock clock,
            @Value("${app.assistant.snowflake.account}") String account,
            @Value("${app.assistant.snowflake.app-user}") String user,
            @Value("${app.assistant.snowflake.app-private-key}") String privateKey,
            @Value("${app.assistant.snowflake.app-role}") String role,
            @Value("${app.assistant.snowflake.warehouse}") String warehouse,
            @Value("${app.assistant.snowflake.database}") String database,
            @Value("${app.assistant.snowflake.url}") String url) {
        this.json = json;
        this.clock = clock;
        this.account = account.strip();
        this.user = user;
        this.privateKey = privateKey;
        this.role = role;
        this.warehouse = warehouse;
        this.database = database;
        this.url = url.isBlank() ? "https://" + this.account + ".snowflakecomputing.com" : url;
    }

    @Override
    public boolean isConnected() {
        return !account.isEmpty();
    }

    @Override
    public Optional<URI> linkFor(UserId endUser, SourceFileId file) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(
                "statement",
                "CALL SET_SYS_CONTEXT('SNOWFLAKE$SESSION_ATTRIBUTES', 'end_user_id', '" + endUser.value() + "');\n"
                        + "CALL AGENT.OPEN_DOCUMENT('" + file.value() + "');");
        body.put("timeout", TIMEOUT.toSeconds());
        body.put("database", database);
        body.put("warehouse", warehouse);
        body.put("role", role);
        body.put("parameters", Map.of("MULTI_STATEMENT_COUNT", "2"));
        JsonNode started = answered(HttpRequest.newBuilder(URI.create(url + "/api/v2/statements"))
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))));
        String link = answered(HttpRequest.newBuilder(URI.create(url + "/api/v2/statements/"
                                + started.path("statementHandles").path(1).asString()))
                        .GET())
                .path("data")
                .path(0)
                .path(0)
                .asString("");
        return link.startsWith("https://") ? Optional.of(URI.create(link)) : Optional.empty();
    }

    private JsonNode answered(HttpRequest.Builder request) {
        try {
            HttpResponse<String> response = client.send(
                    request.timeout(TIMEOUT)
                            .header("Authorization", "Bearer " + jwt().tokenAt(clock.instant()))
                            .header("X-Snowflake-Authorization-Token-Type", "KEYPAIR_JWT")
                            .header("Content-Type", "application/json")
                            .header("Accept", "application/json")
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            JsonNode answer = json.readTree(response.body().isBlank() ? "{}" : response.body());
            if (response.statusCode() != OK) {
                throw new SnowflakeFailedException("Snowflake answered " + response.statusCode() + ": "
                        + answer.path("message").asString("(no message)"));
            }
            return answer;
        } catch (IOException failure) {
            throw new SnowflakeFailedException("Snowflake could not be reached: " + failure.getMessage());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new SnowflakeFailedException("the request to Snowflake was interrupted");
        }
    }

    private synchronized SnowflakeJwt jwt() {
        SnowflakeJwt current = jwt;
        if (current == null) {
            current = new SnowflakeJwt(account, user, privateKey, json);
            jwt = current;
        }
        return current;
    }
}
