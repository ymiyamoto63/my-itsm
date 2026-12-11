package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.AttemptLimits;
import com.example.backend.platform.identity.domain.AttemptKind;
import com.example.backend.shared.domain.TooManyRequestsException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.web.filter.OncePerRequestFilter;

final class SignInLimit extends OncePerRequestFilter {

    private static final Logger LOG = LoggerFactory.getLogger(SignInLimit.class);

    static final String LOGIN = "/api/auth/login";
    static final String EMAIL = "email";

    private final AttemptLimits limits;
    private final AuthenticationFailureHandler rejected;

    SignInLimit(AttemptLimits limits, AuthenticationFailureHandler rejected) {
        this.limits = limits;
        this.rejected = rejected;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !(HttpMethod.POST.matches(request.getMethod()) && LOGIN.equals(request.getRequestURI()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            asAnonymous(
                    () -> limits.ensureAllowed(AttemptKind.SIGN_IN_FAILURE, emailOf(request), request.getRemoteAddr()));
        } catch (TooManyRequestsException exception) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader(
                    HttpHeaders.RETRY_AFTER,
                    String.valueOf(exception.retryAfter().toSeconds()));
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.getWriter()
                    .write("{\"status\":429,\"title\":\"Too Many Requests\",\"detail\":\"too many failed sign-ins;"
                            + " try again later\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    AuthenticationFailureHandler failureHandler() {
        return (HttpServletRequest request, HttpServletResponse response, AuthenticationException exception) -> {
            asAnonymous(() -> limits.record(AttemptKind.SIGN_IN_FAILURE, emailOf(request), request.getRemoteAddr()));
            rejected.onAuthenticationFailure(request, response, exception);
        };
    }

    void signedIn(HttpServletRequest request) {
        LOG.info("SIGN_IN_SUCCESS from {}", request.getRemoteAddr());
        limits.forget(AttemptKind.SIGN_IN_FAILURE, emailOf(request));
    }

    private static String emailOf(HttpServletRequest request) {
        String email = request.getParameter(EMAIL);
        return email == null ? "" : email;
    }

    private static void asAnonymous(Runnable action) {
        SecurityContext previous = SecurityContextHolder.getContext();
        SecurityContext anonymous = SecurityContextHolder.createEmptyContext();
        anonymous.setAuthentication(new AnonymousAuthenticationToken(
                "sign-in-limit", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        SecurityContextHolder.setContext(anonymous);
        try {
            action.run();
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }
}
