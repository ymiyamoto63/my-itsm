package com.example.backend.platform.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

class AttemptLimitsApiTest extends ApiTest {

    private static final String EMAIL = "limited.agent@example.com";
    private static final String OTHER_EMAIL = "other.agent@example.com";
    private static final String PASSWORD = "correct horse battery staple";
    private static final String OFFICE = "203.0.113.10";
    private static final String ELSEWHERE = "198.51.100.20";

    @BeforeEach
    void createUsers() {
        for (String email : new String[] {EMAIL, OTHER_EMAIL}) {
            jdbc.sql("""
                            INSERT INTO users (email, display_name, password_hash, role)
                            VALUES (:email, 'テスト エージェント', :hash, 'AGENT')
                            ON CONFLICT (email) DO NOTHING
                            """)
                    .param("email", email)
                    .param(
                            "hash",
                            Objects.requireNonNull(PasswordEncoderFactories.createDelegatingPasswordEncoder()
                                    .encode(PASSWORD)))
                    .update();
        }
    }

    @Test
    void fiveFailedSignInsLockTheAccountForFifteenMinutesEvenWithTheRightPassword() {
        failSignIns(EMAIL, 5, OFFICE);

        MvcTestResult locked = signIn(EMAIL, PASSWORD, ELSEWHERE);
        assertThat(locked).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(locked).headers().hasValue("Retry-After", "900");
        assertThat(signIn(" Limited.Agent@Example.com ", PASSWORD, ELSEWHERE)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(signIn(OTHER_EMAIL, PASSWORD, OFFICE)).hasStatus(HttpStatus.NO_CONTENT);

        time.advance(Duration.ofMinutes(15));

        assertThat(signIn(EMAIL, PASSWORD, OFFICE)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void signInsSentAtOnceStillStopAtTheLimit() {
        List<Integer> statuses;
        try (ExecutorService senders = Executors.newFixedThreadPool(12)) {
            List<CompletableFuture<MvcTestResult>> sent = IntStream.range(0, 12)
                    .mapToObj(i -> CompletableFuture.supplyAsync(() -> signIn(EMAIL, "wrong", OFFICE), senders))
                    .toList();
            statuses = sent.stream()
                    .map(CompletableFuture::join)
                    .map(result -> result.getResponse().getStatus())
                    .toList();
        }

        assertThat(statuses)
                .filteredOn(status -> status == HttpStatus.UNAUTHORIZED.value())
                .hasSize(5);
        assertThat(statuses)
                .filteredOn(status -> status == HttpStatus.TOO_MANY_REQUESTS.value())
                .hasSize(7);
    }

    @Test
    void fourFailuresStillLetTheRightPasswordIn() {
        failSignIns(EMAIL, 4, OFFICE);

        assertThat(signIn(EMAIL, PASSWORD, OFFICE)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void aSuccessfulSignInForgetsTheEarlierFailures() {
        failSignIns(EMAIL, 4, OFFICE);
        assertThat(signIn(EMAIL, PASSWORD, OFFICE)).hasStatus(HttpStatus.NO_CONTENT);

        failSignIns(EMAIL, 4, OFFICE);

        assertThat(signIn(EMAIL, PASSWORD, OFFICE)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void fiftyFailuresFromOneAddressStopSignInsFromThatAddress() {
        for (int i = 0; i < 50; i++) {
            assertThat(signIn("guess" + i + "@example.com", "wrong", OFFICE)).hasStatus(HttpStatus.UNAUTHORIZED);
        }

        assertThat(signIn(EMAIL, PASSWORD, OFFICE)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(signIn(EMAIL, PASSWORD, ELSEWHERE)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void anEmailGetsAtMostThreeResetLinksAnHour() {
        for (int i = 0; i < 3; i++) {
            assertThat(requestReset(EMAIL, OFFICE)).hasStatus(HttpStatus.NO_CONTENT);
        }

        MvcTestResult fourth = requestReset(" LIMITED.agent@example.com", ELSEWHERE);
        assertThat(fourth).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(fourth).headers().hasValue("Retry-After", "3600");
        assertThat(requestReset(OTHER_EMAIL, OFFICE)).hasStatus(HttpStatus.NO_CONTENT);

        time.advance(Duration.ofHours(1));

        assertThat(requestReset(EMAIL, OFFICE)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void oneAddressCanAskForTwentyResetLinksAnHour() {
        for (int i = 0; i < 20; i++) {
            assertThat(requestReset("someone" + i + "@example.com", OFFICE)).hasStatus(HttpStatus.NO_CONTENT);
        }

        assertThat(requestReset(EMAIL, OFFICE)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(requestReset(EMAIL, ELSEWHERE)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void anEmailCanSignUpAtMostThreeTimesAnHour() {
        jdbc.sql("""
                        INSERT INTO sign_up_settings (customer_sign_up) VALUES (true)
                        ON CONFLICT (id) DO UPDATE SET customer_sign_up = true
                        """).update();
        String newcomer = "newcomer@example.com";
        for (int i = 0; i < 3; i++) {
            assertThat(signUp(newcomer, OFFICE)).hasStatus(HttpStatus.NO_CONTENT);
        }

        assertThat(signUp(newcomer, ELSEWHERE)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void attemptsOlderThanTheLongestWindowAreDeleted() {
        failSignIns(EMAIL, 2, OFFICE);
        time.advance(Duration.ofHours(1));

        failSignIns(OTHER_EMAIL, 1, OFFICE);

        assertThat(jdbc.sql("SELECT account FROM limited_attempts")
                        .query(String.class)
                        .list())
                .containsExactly(OTHER_EMAIL);
    }

    private void failSignIns(String email, int times, String address) {
        for (int i = 0; i < times; i++) {
            assertThat(signIn(email, "wrong", address)).hasStatus(HttpStatus.UNAUTHORIZED);
        }
    }

    private MvcTestResult signIn(String email, String password, String address) {
        return mvc.post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("email", email)
                .param("password", password)
                .with(csrf())
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                })
                .exchange();
    }

    private MvcTestResult requestReset(String email, String address) {
        return sendFrom("/api/password-reset", Map.of("email", email), address);
    }

    private MvcTestResult signUp(String email, String address) {
        return sendFrom("/api/sign-up", Map.of("email", email, "displayName", "新しい お客様"), address);
    }

    private MvcTestResult sendFrom(String uri, Map<String, String> body, String address) {
        return mvc.post()
                .uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))
                .with(csrf())
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                })
                .exchange();
    }
}
