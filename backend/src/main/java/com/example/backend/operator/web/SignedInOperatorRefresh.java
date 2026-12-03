package com.example.backend.operator.web;

import com.example.backend.operator.application.Operators;
import com.example.backend.operator.application.SignedInOperator;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

final class SignedInOperatorRefresh extends OncePerRequestFilter {

    private final Operators operators;

    SignedInOperatorRefresh(Operators operators) {
        this.operators = operators;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && !(authentication instanceof AnonymousAuthenticationToken)
                && !(authentication.getPrincipal() instanceof SignedInOperator signedIn
                        && operators
                                .find(signedIn.operator().id())
                                .filter(signedIn::isStillValidFor)
                                .isPresent())) {
            SecurityContextHolder.clearContext();
        }
        chain.doFilter(request, response);
    }
}
