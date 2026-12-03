package com.example.backend.serviceaccount.web;

import com.example.backend.identity.application.SignedInUser;
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.tenant.application.CurrentServiceAccounts;
import com.example.backend.tenant.application.CurrentServiceAccounts.Visibility;
import com.example.backend.tenant.application.CurrentTenant;
import com.example.backend.tenant.domain.ServiceAccountId;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterProperties;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(SecurityFilterProperties.DEFAULT_FILTER_ORDER + 1)
class ServiceAccountScopeFilter extends OncePerRequestFilter {

    static final String TARGET_HEADER = "X-Service-Account";
    static final String CHOSEN = ServiceAccountScopeFilter.class.getName() + ".chosen";

    private final ObjectProvider<ServiceAccountSelection> selection;

    ServiceAccountScopeFilter(ObjectProvider<ServiceAccountSelection> selection) {
        this.selection = selection;
    }

    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (CurrentTenant.get().isEmpty()) {
            chain.doFilter(request, response);
            return;
        }
        try (var _ = CurrentServiceAccounts.enter(visibilityOf(request))) {
            chain.doFilter(request, response);
        }
    }

    private Visibility visibilityOf(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof SignedInUser signedIn) {
            return selection
                    .getObject()
                    .visibilityFor(signedIn.user(), chosen(request.getSession(false)), target(request));
        }
        return selection.getObject().forRequestsWithoutAUser();
    }

    private static Optional<ServiceAccountId> chosen(@Nullable HttpSession session) {
        return Optional.ofNullable(session)
                .map(existing -> existing.getAttribute(CHOSEN))
                .filter(ServiceAccountId.class::isInstance)
                .map(ServiceAccountId.class::cast);
    }

    private static Optional<ServiceAccountId> target(HttpServletRequest request) {
        try {
            return Optional.ofNullable(request.getHeader(TARGET_HEADER))
                    .map(UUID::fromString)
                    .map(ServiceAccountId::new);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
