package com.example.backend.operator.web;

import com.example.backend.operator.application.OperatorAccount;
import com.example.backend.operator.application.Operators;
import com.example.backend.operator.application.SignedInOperator;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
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
        if (authentication != null && !(authentication instanceof AnonymousAuthenticationToken)) {
            Optional<OperatorAccount> account = authentication.getPrincipal() instanceof SignedInOperator signedIn
                    ? operators.find(signedIn.operator().id()).filter(signedIn::isStillValidFor)
                    : Optional.empty();
            if (account.isPresent()) {
                SignedInOperator refreshed = new SignedInOperator(account.get());
                refreshed.eraseCredentials();
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(refreshed, null, refreshed.getAuthorities()));
                SecurityContextHolder.setContext(context);
            } else {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }
}
