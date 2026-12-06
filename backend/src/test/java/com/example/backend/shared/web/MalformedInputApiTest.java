package com.example.backend.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.ApiTest;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
    void datesOutsideFourDigitYearsAreRejectedInQueriesAndBodies() {
        assertThat(get("/api/changes?from=+10000-01-01T00:00:00Z&to=+10000-01-02T00:00:00Z", admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/changes?from=0000-12-31T00:00:00Z&to=0001-01-02T00:00:00Z", admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/changes?from=9999-12-30T00:00:00Z&to=9999-12-31T00:00:00Z", admin))
                .hasStatusOk();
        assertThat(post(
                        "/api/contracts",
                        Map.of(
                                "serviceId",
                                UUID.randomUUID().toString(),
                                "companyId",
                                UUID.randomUUID().toString(),
                                "startsOn",
                                "+999999999-12-31"),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aPropertyThatTheApiDoesNotKnowIsRejected() {
        assertThat(post("/api/departments", Map.of("name", "知らない項目", "members", List.of(), "member", "x"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/departments", Map.of("name", "知っている項目だけ", "members", List.of()), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    void theApiDescriptionForFuzzingIsServedOnlyInDevelopment() {
        assertThatThrownBy(() -> get("/api/openapi.json", admin))
                .isInstanceOf(AssertionError.class)
                .hasMessageStartingWith("no endpoint serves GET /api/openapi.json");
    }
}
