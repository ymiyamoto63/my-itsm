package com.example.backend.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
}
