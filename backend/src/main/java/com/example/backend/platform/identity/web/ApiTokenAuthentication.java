package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.ApiTokenSignIn;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

final class ApiTokenAuthentication extends OncePerRequestFilter {

    static final String SCHEME = "Bearer ";
    static final RequestMatcher BEARER_REQUESTS =
            request -> request.getRequestURI().startsWith("/api/")
                    && request.getHeader(HttpHeaders.AUTHORIZATION) != null
                    && request.getHeader(HttpHeaders.AUTHORIZATION).startsWith(SCHEME);

    private final ApiTokenSignIn signIn;

    ApiTokenAuthentication(ApiTokenSignIn signIn) {
        this.signIn = signIn;
    }

    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        signIn.authenticate(header.substring(SCHEME.length()))
                .ifPresent(user -> SecurityContextHolder.getContext()
                        .setAuthentication(
                                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities())));
        chain.doFilter(request, response);
    }
}
