package com.example.backend.integration.assistant.infrastructure;

import com.example.backend.integration.assistant.application.AssistantAgent;
import com.example.backend.integration.assistant.domain.ConversationTurn;
import com.example.backend.integration.assistant.domain.SearchResult;
import com.example.backend.platform.identity.domain.UserId;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class CortexAgentApi implements AssistantAgent {

    static final String SEARCH_TOOL = "search_knowledge";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration ANSWER_TIMEOUT = Duration.ofMinutes(2);
    private static final int OK = 200;

    private final JsonMapper json;
    private final Clock clock;
    private final String account;
    private final String user;
    private final String privateKey;
    private final String role;
    private final String database;
    private final String agent;
    private final String url;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private @Nullable SnowflakeJwt jwt;

    CortexAgentApi(
            JsonMapper json,
            Clock clock,
            @Value("${app.assistant.snowflake.account}") String account,
            @Value("${app.assistant.snowflake.app-user}") String user,
            @Value("${app.assistant.snowflake.app-private-key}") String privateKey,
            @Value("${app.assistant.snowflake.app-role}") String role,
            @Value("${app.assistant.snowflake.database}") String database,
            @Value("${app.assistant.snowflake.agent}") String agent,
            @Value("${app.assistant.snowflake.url}") String url) {
        this.json = json;
        this.clock = clock;
        this.account = account.strip();
        this.user = user;
        this.privateKey = privateKey;
        this.role = role;
        this.database = database;
        this.agent = agent;
        this.url = url.isBlank() ? "https://" + this.account + ".snowflakecomputing.com" : url;
    }

    @Override
    public boolean isConnected() {
        return !account.isEmpty();
    }

    @Override
    public void run(UserId endUser, List<ConversationTurn> conversation, Listener listener) {
        int dot = agent.indexOf('.');
        URI endpoint = URI.create(url + "/api/v2/databases/" + database + "/schemas/" + agent.substring(0, dot)
                + "/agents/" + agent.substring(dot + 1) + ":run");
        HttpResponse<Stream<String>> response = send(HttpRequest.newBuilder(endpoint)
                .timeout(ANSWER_TIMEOUT)
                .header("Authorization", "Bearer " + jwt().tokenAt(clock.instant()))
                .header("X-Snowflake-Authorization-Token-Type", "KEYPAIR_JWT")
                .header("X-Snowflake-Role", role)
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body(endUser, conversation))))
                .build());
        try (Stream<String> lines = response.body()) {
            if (response.statusCode() != OK) {
                throw new SnowflakeFailedException(
                        "the agent answered " + response.statusCode() + ": " + String.join(" ", lines.toList()));
            }
            read(lines.iterator(), listener);
        }
    }

    private Map<String, Object> body(UserId endUser, List<ConversationTurn> conversation) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(
                "messages",
                conversation.stream()
                        .map(turn -> Map.of(
                                "role",
                                turn.speaker().name().toLowerCase(Locale.ROOT),
                                "content",
                                List.of(Map.of("type", "text", "text", turn.text()))))
                        .toList());
        body.put("stream", true);
        body.put(
                "variables",
                Map.of(
                        "end_user_id",
                        Map.of(
                                "value",
                                endUser.value().toString(),
                                "type",
                                "string",
                                "is_immutable_session_attribute",
                                true)));
        return body;
    }

    private void read(Iterator<String> lines, Listener listener) {
        String event = "message";
        StringBuilder data = new StringBuilder();
        while (lines.hasNext()) {
            String line = lines.next();
            if (line.isEmpty()) {
                dispatch(event, data.toString(), listener);
                event = "message";
                data.setLength(0);
            } else if (line.startsWith("event:")) {
                event = line.substring("event:".length()).strip();
            } else if (line.startsWith("data:")) {
                if (!data.isEmpty()) {
                    data.append('\n');
                }
                data.append(line.substring("data:".length()).strip());
            }
        }
        dispatch(event, data.toString(), listener);
    }

    private void dispatch(String event, String data, Listener listener) {
        if (data.isEmpty() || data.equals("[DONE]")) {
            return;
        }
        switch (event) {
            case "response.text.delta" ->
                listener.text(json.readTree(data).path("text").asString(""));
            case "response.tool_result" -> {
                JsonNode result = json.readTree(data);
                if (result.path("name").asString("").equals(SEARCH_TOOL)) {
                    listener.searched(resultsOf(result));
                }
            }
            case "error" ->
                throw new SnowflakeFailedException("the agent failed: "
                        + json.readTree(data).path("message").asString("(no message)"));
            default -> {}
        }
    }

    private static List<SearchResult> resultsOf(JsonNode toolResult) {
        List<SearchResult> results = new ArrayList<>();
        for (JsonNode content : toolResult.path("content")) {
            for (JsonNode found : content.path("json").path("results")) {
                results.add(new SearchResult(
                        found.path("n").asInt(0),
                        found.path("document_id").asString(""),
                        found.path("title").asString(""),
                        found.path("path").asString("")));
            }
        }
        return results;
    }

    private HttpResponse<Stream<String>> send(HttpRequest request) {
        try {
            return client.send(request, HttpResponse.BodyHandlers.ofLines());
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
