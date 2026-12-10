package com.example.backend.platform.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.identity.application.AttemptLimits;
import com.example.backend.platform.identity.application.LimitedAttempts;
import com.example.backend.platform.identity.domain.AttemptKind;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(OutputCaptureExtension.class)
class SignInLimitTest {

    private final Attempts attempts = new Attempts();
    private final List<String> rejected = new ArrayList<>();
    private final SignInLimit limit = new SignInLimit(
            new AttemptLimits(attempts, Clock.fixed(Instant.parse("2026-12-10T00:00:00Z"), ZoneOffset.UTC)),
            (request, response, exception) -> rejected.add(exception.getMessage()));

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void recordsAFailureAsAnonymousAndRestoresTheCallersContext() throws Exception {
        SecurityContext previous = SecurityContextHolder.createEmptyContext();
        previous.setAuthentication(new TestingAuthenticationToken("caller", "secret"));
        SecurityContextHolder.setContext(previous);

        limit.failureHandler()
                .onAuthenticationFailure(login(), new MockHttpServletResponse(), new BadCredentialsException("wrong"));

        assertThat(attempts.added).containsExactly("alice@example.com");
        assertThat(attempts.addedBy).isInstanceOf(AnonymousAuthenticationToken.class);
        assertThat(rejected).containsExactly("wrong");
        assertThat(SecurityContextHolder.getContext()).isSameAs(previous);
    }

    @Test
    void answersTooManyRequestsWithAProblemOnceTheLimitIsReached() throws Exception {
        attempts.count = 1_000;
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        limit.doFilter(login(), response, chain);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
        assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString()).contains("\"status\":429").contains("too many failed sign-ins");
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void logsEachFailureAndEachRefusalWithTheClientAddressButNotTheAccount(CapturedOutput output) throws Exception {
        limit.failureHandler()
                .onAuthenticationFailure(login(), new MockHttpServletResponse(), new BadCredentialsException("wrong"));
        attempts.count = 1_000;
        limit.doFilter(login(), new MockHttpServletResponse(), new MockFilterChain());

        assertThat(output.getOut())
                .contains("SIGN_IN_FAILURE from 192.0.2.7")
                .contains("refused SIGN_IN_FAILURE from 192.0.2.7")
                .doesNotContainIgnoringCase("alice@example.com");
    }

    private static MockHttpServletRequest login() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", SignInLimit.LOGIN);
        request.setParameter(SignInLimit.EMAIL, " Alice@Example.com ");
        request.setRemoteAddr("192.0.2.7");
        return request;
    }

    private static final class Attempts implements LimitedAttempts {

        private final List<String> added = new ArrayList<>();
        private @Nullable Authentication addedBy;
        private long count;

        @Override
        public long countByAccount(AttemptKind kind, String account, OffsetDateTime since) {
            return count;
        }

        @Override
        public long countByClientAddress(AttemptKind kind, String clientAddress, OffsetDateTime since) {
            return count;
        }

        @Override
        public void add(AttemptKind kind, String account, String clientAddress, OffsetDateTime at) {
            added.add(account);
            addedBy = SecurityContextHolder.getContext().getAuthentication();
        }

        @Override
        public void forget(AttemptKind kind, String account) {}

        @Override
        public void deleteBefore(OffsetDateTime cutoff) {}
    }
}
