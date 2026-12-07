package com.example.backend.integration.assistant.infrastructure;

import com.example.backend.integration.assistant.application.AssistantStore;
import com.example.backend.integration.assistant.domain.AudienceKey;
import com.example.backend.integration.assistant.domain.Entitlement;
import com.example.backend.integration.assistant.domain.KnowledgeDocument;
import com.example.backend.integration.assistant.domain.SyncPlan;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class SnowflakeSqlApi implements AssistantStore {

    private static final Duration TIMEOUT = Duration.ofSeconds(60);
    private static final Duration POLL_INTERVAL = Duration.ofSeconds(1);
    private static final int MAX_POLLS = 60;
    private static final int OK = 200;
    private static final int STILL_RUNNING = 202;

    private final JsonMapper json;
    private final Clock clock;
    private final String account;
    private final String user;
    private final String privateKey;
    private final String role;
    private final String warehouse;
    private final String database;
    private final String appUser;
    private final String url;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private @Nullable SnowflakeJwt jwt;

    SnowflakeSqlApi(
            JsonMapper json,
            Clock clock,
            @Value("${app.assistant.snowflake.account}") String account,
            @Value("${app.assistant.snowflake.user}") String user,
            @Value("${app.assistant.snowflake.private-key}") String privateKey,
            @Value("${app.assistant.snowflake.role}") String role,
            @Value("${app.assistant.snowflake.warehouse}") String warehouse,
            @Value("${app.assistant.snowflake.database}") String database,
            @Value("${app.assistant.snowflake.app-user}") String appUser,
            @Value("${app.assistant.snowflake.url}") String url) {
        this.json = json;
        this.clock = clock;
        this.account = account.strip();
        this.user = user;
        this.privateKey = privateKey;
        this.role = role;
        this.warehouse = warehouse;
        this.database = database;
        this.appUser = appUser;
        this.url = url.isBlank() ? "https://" + this.account + ".snowflakecomputing.com" : url;
    }

    @Override
    public boolean isConnected() {
        return !account.isEmpty();
    }

    @Override
    public void apply(SyncPlan plan) {
        for (Entitlement revoked : plan.revoked()) {
            run(
                    "DELETE FROM SECURITY.ENTITLEMENTS WHERE END_USER_ID = ? AND APP_USER = ? AND AUDIENCE_KEY = ?",
                    text(revoked.endUser().value().toString()),
                    text(appUser),
                    text(revoked.key().value()));
        }
        for (String removed : plan.removedDocuments()) {
            run("DELETE FROM KNOWLEDGE.DOCUMENTS WHERE DOCUMENT_ID = ?", text(removed));
            run("DELETE FROM KNOWLEDGE.DOCUMENT_CHUNKS WHERE DOCUMENT_ID = ?", text(removed));
        }
        for (KnowledgeDocument document : plan.changedDocuments()) {
            String audience = audienceOf(document);
            run(
                    """
                    MERGE INTO KNOWLEDGE.DOCUMENTS T
                    USING (SELECT ? AS DOCUMENT_ID, ? AS SOURCE, ? AS TITLE, ? AS PATH,
                                  PARSE_JSON(?)::ARRAY AS AUDIENCE_KEYS, ? AS PUBLISHED,
                                  TO_TIMESTAMP_TZ(?) AS UPDATED_AT) S
                    ON T.DOCUMENT_ID = S.DOCUMENT_ID
                    WHEN MATCHED THEN UPDATE SET TITLE = S.TITLE, PATH = S.PATH, AUDIENCE_KEYS = S.AUDIENCE_KEYS,
                        PUBLISHED = S.PUBLISHED, UPDATED_AT = S.UPDATED_AT
                    WHEN NOT MATCHED THEN INSERT (DOCUMENT_ID, SOURCE, TITLE, PATH, AUDIENCE_KEYS, PUBLISHED, UPDATED_AT)
                        VALUES (S.DOCUMENT_ID, S.SOURCE, S.TITLE, S.PATH, S.AUDIENCE_KEYS, S.PUBLISHED, S.UPDATED_AT)
                    """,
                    text(document.id()),
                    text(document.id().substring(0, document.id().indexOf(':'))),
                    text(document.title()),
                    text(document.path()),
                    text(audience),
                    binding("BOOLEAN", String.valueOf(document.published())),
                    text(clock.instant().toString()));
            run("DELETE FROM KNOWLEDGE.DOCUMENT_CHUNKS WHERE DOCUMENT_ID = ?", text(document.id()));
            for (int index = 0; index < document.chunks().size(); index++) {
                run(
                        "INSERT INTO KNOWLEDGE.DOCUMENT_CHUNKS (DOCUMENT_ID, CHUNK_NO, CHUNK_TEXT, AUDIENCE_KEYS)"
                                + " SELECT ?, ?, ?, PARSE_JSON(?)::ARRAY",
                        text(document.id()),
                        binding("FIXED", String.valueOf(index + 1)),
                        text(document.chunks().get(index)),
                        text(audience));
            }
        }
        for (Entitlement granted : plan.granted()) {
            LocalDate validTo = granted.validTo();
            run(
                    """
                    MERGE INTO SECURITY.ENTITLEMENTS T
                    USING (SELECT ? AS END_USER_ID, ? AS APP_USER, ? AS AUDIENCE_KEY, TRY_TO_DATE(?) AS VALID_TO, TO_DATE(?) AS VALID_FROM) S
                    ON T.END_USER_ID = S.END_USER_ID AND T.APP_USER = S.APP_USER AND T.AUDIENCE_KEY = S.AUDIENCE_KEY
                    WHEN MATCHED THEN UPDATE SET VALID_TO = S.VALID_TO
                    WHEN NOT MATCHED THEN INSERT (END_USER_ID, APP_USER, AUDIENCE_KEY, VALID_FROM, VALID_TO)
                        VALUES (S.END_USER_ID, S.APP_USER, S.AUDIENCE_KEY, S.VALID_FROM, S.VALID_TO)
                    """,
                    text(granted.endUser().value().toString()),
                    text(appUser),
                    text(granted.key().value()),
                    binding("TEXT", validTo == null ? null : validTo.toString()),
                    text(LocalDate.now(clock).toString()));
        }
    }

    private String audienceOf(KnowledgeDocument document) {
        return json.writeValueAsString(
                document.audience().stream().map(AudienceKey::value).sorted().toList());
    }

    private void run(String statement, Binding... bindings) {
        Map<String, Object> numbered = new LinkedHashMap<>();
        for (int index = 0; index < bindings.length; index++) {
            numbered.put(String.valueOf(index + 1), bindings[index]);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("statement", statement);
        body.put("timeout", TIMEOUT.toSeconds());
        body.put("database", database);
        body.put("warehouse", warehouse);
        body.put("role", role);
        body.put("bindings", numbered);
        HttpResponse<String> response = send(HttpRequest.newBuilder(URI.create(url + "/api/v2/statements"))
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))));
        for (int poll = 0; response.statusCode() == STILL_RUNNING && poll < MAX_POLLS; poll++) {
            pause();
            String handle =
                    json.readTree(response.body()).path("statementHandle").asString();
            response = send(HttpRequest.newBuilder(URI.create(url + "/api/v2/statements/" + handle))
                    .GET());
        }
        if (response.statusCode() != OK) {
            JsonNode problem = json.readTree(response.body().isBlank() ? "{}" : response.body());
            throw new SnowflakeFailedException("Snowflake answered " + response.statusCode() + ": "
                    + problem.path("message").asString("(no message)"));
        }
    }

    private HttpResponse<String> send(HttpRequest.Builder request) {
        try {
            return client.send(
                    request.timeout(TIMEOUT)
                            .header("Authorization", "Bearer " + jwt().tokenAt(clock.instant()))
                            .header("X-Snowflake-Authorization-Token-Type", "KEYPAIR_JWT")
                            .header("Content-Type", "application/json")
                            .header("Accept", "application/json")
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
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

    private static void pause() {
        try {
            Thread.sleep(POLL_INTERVAL);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new SnowflakeFailedException("the request to Snowflake was interrupted");
        }
    }

    private static Binding text(String value) {
        return binding("TEXT", value);
    }

    private static Binding binding(String type, @Nullable String value) {
        return new Binding(type, value);
    }

    record Binding(String type, @Nullable String value) {}

    static final class SnowflakeFailedException extends RuntimeException {

        SnowflakeFailedException(String message) {
            super(message);
        }
    }
}
