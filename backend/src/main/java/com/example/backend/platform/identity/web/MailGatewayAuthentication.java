package com.example.backend.platform.identity.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

final class MailGatewayAuthentication extends OncePerRequestFilter {

    private static final String SCHEME = "Bearer ";

    private final byte[] token;

    MailGatewayAuthentication(String token) {
        this.token = token.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (token.length > 0 && header != null && header.startsWith(SCHEME)) {
            byte[] presented = header.substring(SCHEME.length()).getBytes(StandardCharsets.UTF_8);
            if (MessageDigest.isEqual(token, presented)) {
                SecurityContextHolder.getContext()
                        .setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                                "mail-gateway", null, List.of(new SimpleGrantedAuthority("ROLE_MAIL_GATEWAY"))));
            }
        }
        chain.doFilter(request, response);
    }
}
