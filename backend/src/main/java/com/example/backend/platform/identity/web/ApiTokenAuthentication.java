package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.ApiTokenSignIn;
import com.example.backend.platform.identity.application.ApiTokenSignedIn;
import com.example.backend.platform.identity.domain.ApiTokenScope;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

final class ApiTokenAuthentication extends OncePerRequestFilter {

    static final String SCHEME = "Bearer ";
    static final String TOOLS = ApiTokenScope.MCP_PATH;
    static final RequestMatcher BEARER_REQUESTS =
            request -> request.getRequestURI().equals(TOOLS)
                    || (request.getRequestURI().startsWith("/api/") && hasBearer(request));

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
        if (header != null && header.startsWith(SCHEME)) {
            Optional<ApiTokenSignedIn> signedIn = signIn.authenticate(header.substring(SCHEME.length()));
            if (signedIn.isPresent() && !signedIn.get().scope().allows(request.getRequestURI())) {
                response.sendError(HttpStatus.FORBIDDEN.value(), "the API token is only for " + ApiTokenScope.MCP_PATH);
                return;
            }
            signedIn.map(ApiTokenSignedIn::user)
                    .ifPresent(user -> SecurityContextHolder.getContext()
                            .setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                                    user, null, user.getAuthorities())));
        }
        chain.doFilter(request, response);
    }

    private static boolean hasBearer(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        return header != null && header.startsWith(SCHEME);
    }
}
