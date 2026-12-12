package com.example.backend.servicedesk.participant;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class RequestPeopleApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor alice;
    private RequestPostProcessor bob;
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        RequestPostProcessor admin = signedIn("people.admin@example.com", "管理者", "ADMIN");
        alice = signedIn("people.alice@example.com", "アリス", "CUSTOMER");
        bob = signedIn("people.bob@example.com", "ボブ", "CUSTOMER");
        inOneCompany("people.alice@example.com", "people.bob@example.com");
        itServiceKey = "PP" + KEYS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "関係者", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R65-3-1", value = "報告者がメールアドレスを入れると、アカウントのある人は参加者に、アカウントの無い人はメールだけを受け取る関係者になり、1 つの一覧に並ぶ")
    void oneAddressAddsAParticipantOrAMailCopy() {
        String key = submit();
        String people = "/api/requests/" + key + "/participants";
        String copy = "boss." + itServiceKey.toLowerCase(java.util.Locale.ROOT) + "@example.com";

        assertThat(post(people, Map.of("email", "people.bob@example.com"), alice))
                .hasStatusOk();
        assertThat(post(people, Map.of("email", copy), alice)).hasStatusOk();

        assertThat(readAll(get(people, alice), "$[*].name")).containsExactly("ボブ", copy);
        assertThat(readAll(get(people, alice), "$[?(@.account == true)].name")).containsExactly("ボブ");
        assertThat(readAll(get("/api/requests/" + key, alice), "$.participants[*].displayName"))
                .containsExactly("ボブ");
        assertThat(get("/api/requests/" + key, bob)).hasStatusOk();

        assertThat(delete(people + "/emails/" + copy, alice)).hasStatusOk();
        assertThat(readAll(get(people, alice), "$[*].name")).containsExactly("ボブ");
    }

    private String submit() {
        return read(
                post(
                        "/api/services/" + itServiceKey + "/requests",
                        Map.of("requestTypeId", typeId, "summary", "共有", "details", "", "answers", Map.of()),
                        alice),
                "$.key");
    }
}
