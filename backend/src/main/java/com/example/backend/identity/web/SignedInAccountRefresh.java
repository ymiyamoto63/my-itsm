package com.example.backend.identity.web;

import com.example.backend.identity.application.SignedInUser;
import com.example.backend.identity.application.UserAccount;
import com.example.backend.identity.application.Users;
import com.example.backend.tenant.application.CurrentTenant;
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

final class SignedInAccountRefresh extends OncePerRequestFilter {

    private final Users users;

    SignedInAccountRefresh(Users users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && !(authentication instanceof AnonymousAuthenticationToken)) {
            Optional<UserAccount> account = authentication.getPrincipal() instanceof SignedInUser signedIn
                            && CurrentTenant.get().isPresent()
                    ? users.findAccountById(signedIn.user().id()).filter(signedIn::isStillValidFor)
                    : Optional.empty();
            if (account.isPresent()) {
                SignedInUser refreshed = new SignedInUser(account.get());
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
