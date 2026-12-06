package com.example.backend.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class MalformedInputApiTest extends ApiTest {

    private RequestPostProcessor admin;

    @BeforeEach
    void setUp() {
        admin = signedIn("malformed.admin@example.com", "管理者", "ADMIN");
    }

    @Test
    void aNulCharacterInTheBodyIsRejectedBeforeItReachesTheDatabase() {
        assertThat(post(
                        "/api/services",
                        Map.of("key", uniqueItServiceKey(), "name", "a\u0000b", "description", ""),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aListThatHoldsNullIsRejected() {
        assertThat(post("/api/departments", Map.of("name", "空の所属者", "members", Arrays.asList((Object) null)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void theApiDescriptionForFuzzingIsServedOnlyInDevelopment() {
        assertThat(get("/api/openapi.json", admin)).hasStatus(HttpStatus.NOT_FOUND);
    }
}
