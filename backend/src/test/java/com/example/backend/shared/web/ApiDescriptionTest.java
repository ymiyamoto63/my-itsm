package com.example.backend.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@TestPropertySource(properties = "springdoc.api-docs.enabled=true")
class ApiDescriptionTest extends ApiTest {

    static final Path COMMITTED = Path.of("../docs/openapi.json");
    static final Path SERVED = Path.of("target/openapi.json");

    private static final String SCHEMAS = "#/components/schemas/";
    private static final Pattern NEVER_SENT = Pattern.compile("(?i)password|hash");

    private static final JsonMapper JSON =
            JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

    @Test
    void theCommittedApiDescriptionIsTheOneTheBackendServes() throws IOException {
        ObjectNode served = (ObjectNode)
                JSON.readTree(body(get("/api/openapi.json", signedIn("api.description@example.com", "管理者", "ADMIN"))));
        served.remove("servers");
        Files.writeString(SERVED, JSON.writeValueAsString(served) + "\n", StandardCharsets.UTF_8);

        JsonNode committed = JSON.readTree(Files.readString(COMMITTED, StandardCharsets.UTF_8));

        assertThat(committed)
                .as(
                        "the API changed: copy backend/%s to docs/openapi.json, then run node scripts/check-api-types.mjs --write",
                        SERVED)
                .isEqualTo(served);
    }

    @Test
    void everyResponseWithABodyDescribesIt() throws IOException {
        JsonNode api = JSON.readTree(Files.readString(COMMITTED, StandardCharsets.UTF_8));
        List<String> undescribed = new ArrayList<>();
        for (Map.Entry<String, JsonNode> path : api.path("paths").properties()) {
            for (Map.Entry<String, JsonNode> operation : path.getValue().properties()) {
                for (Map.Entry<String, JsonNode> response :
                        operation.getValue().path("responses").properties()) {
                    JsonNode content = response.getValue().path("content");
                    String where = operation.getKey() + " " + path.getKey() + " " + response.getKey();
                    if (content.isObject() && content.isEmpty()) {
                        undescribed.add(where);
                    }
                    for (JsonNode media : content) {
                        JsonNode schema = media.path("schema");
                        if (schema.isEmpty()
                                || (schema.has("items") && schema.path("items").isEmpty())) {
                            undescribed.add(where);
                        }
                    }
                }
            }
        }

        assertThat(undescribed)
                .as("responses whose schema the API description lost (look for a graceful exception in the log)")
                .isEmpty();
    }

    @Test
    void noResponseCarriesAPasswordOrAHash() throws IOException {
        JsonNode api = JSON.readTree(Files.readString(COMMITTED, StandardCharsets.UTF_8));
        JsonNode schemas = api.path("components").path("schemas");
        Set<String> visited = new HashSet<>();
        List<String> found = new ArrayList<>();
        for (JsonNode pathItem : api.path("paths")) {
            for (JsonNode operation : pathItem) {
                collectSentNames(operation.path("responses"), "response", schemas, visited, found);
            }
        }

        assertThat(visited).as("the response schemas that were read").isNotEmpty();
        assertThat(found)
                .as("response properties that look like a password or a hash")
                .isEmpty();
    }

    private static void collectSentNames(
            JsonNode node, String owner, JsonNode schemas, Set<String> visited, List<String> found) {
        if (node.isObject()) {
            JsonNode ref = node.path("$ref");
            if (ref.isString() && ref.asString().startsWith(SCHEMAS)) {
                String name = ref.asString().substring(SCHEMAS.length());
                if (visited.add(name)) {
                    collectSentNames(Objects.requireNonNull(schemas.get(name)), name, schemas, visited, found);
                }
            }
            for (Map.Entry<String, JsonNode> property : node.path("properties").properties()) {
                if (NEVER_SENT.matcher(property.getKey()).find()) {
                    found.add(owner + "." + property.getKey());
                }
            }
        }
        for (JsonNode child : node) {
            collectSentNames(child, owner, schemas, visited, found);
        }
    }
}
