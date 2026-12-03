package com.example.backend.tenant.web;

import com.example.backend.tenant.application.CurrentServiceAccounts;
import com.example.backend.tenant.application.CurrentTenant;
import com.example.backend.tenant.application.Tenants;
import com.example.backend.tenant.domain.Tenant;
import com.example.backend.tenant.domain.TenantId;
import com.example.backend.tenant.domain.TenantSlug;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UriUtils;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class TenantFilter extends OncePerRequestFilter {

    private static final Pattern TENANT_PATH = Pattern.compile("/t/([^/]+)(/.*)");
    private static final String TENANT_OF_THE_REQUEST = TenantFilter.class.getName() + ".tenant";
    private static final String MAIL_GATEWAY_PATH = "/api/inbound-mail";
    private static final String OPERATOR_PATHS = "/api/operator/";
    static final String CONTEXT_PATH = "/api/context";

    private final ObjectProvider<Tenants> tenants;
    private final String domain;

    TenantFilter(ObjectProvider<Tenants> tenants, @Value("${app.tenant.domain:}") String domain) {
        this.tenants = tenants;
        this.domain = domain;
    }

    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getDispatcherType() == DispatcherType.ASYNC) {
            serve((TenantId) request.getAttribute(TENANT_OF_THE_REQUEST), request, response, chain);
            return;
        }
        String decoded = UriUtils.decode(request.getRequestURI(), StandardCharsets.UTF_8);
        if (domain.isEmpty()) {
            Matcher path = TENANT_PATH.matcher(decoded);
            if (path.matches()) {
                Matcher raw = TENANT_PATH.matcher(request.getRequestURI());
                if (raw.matches() && raw.group(1).equals(path.group(1)) && !isForOperators(path.group(2))) {
                    serveWithin(
                            find(raw.group(1)),
                            new WithinTenant(request, raw.group(2), path.group(2)),
                            response,
                            chain);
                } else {
                    response.setStatus(HttpStatus.NOT_FOUND.value());
                }
                return;
            }
        } else if (request.getServerName().endsWith("." + domain)) {
            if (isForOperators(decoded)) {
                response.setStatus(HttpStatus.NOT_FOUND.value());
                return;
            }
            String host = request.getServerName();
            serveWithin(find(host.substring(0, host.length() - domain.length() - 1)), request, response, chain);
            return;
        }
        if (decoded.startsWith("/api/")
                && !decoded.equals(MAIL_GATEWAY_PATH)
                && !decoded.equals(CONTEXT_PATH)
                && !isForOperators(decoded)) {
            response.setStatus(HttpStatus.NOT_FOUND.value());
            return;
        }
        serve(null, request, response, chain);
    }

    private static boolean isForOperators(String path) {
        return path.startsWith(OPERATOR_PATHS);
    }

    private Optional<Tenant> find(String slug) {
        return TenantSlug.parse(slug).flatMap(tenants.getObject()::findActiveBySlug);
    }

    private static void serveWithin(
            Optional<Tenant> tenant, HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (tenant.isEmpty()) {
            response.setStatus(HttpStatus.NOT_FOUND.value());
            return;
        }
        request.setAttribute(TENANT_OF_THE_REQUEST, tenant.get().id());
        serve(tenant.get().id(), request, response, chain);
    }

    private static void serve(
            @Nullable TenantId tenant, HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try (var _ = tenant == null ? CurrentTenant.leave() : CurrentTenant.enter(tenant);
                var _ = CurrentServiceAccounts.leave()) {
            chain.doFilter(request, response);
        }
    }

    private static final class WithinTenant extends HttpServletRequestWrapper {

        private final String path;
        private final String decodedPath;

        private WithinTenant(HttpServletRequest request, String path, String decodedPath) {
            super(request);
            this.path = path;
            this.decodedPath = decodedPath;
        }

        @Override
        public String getRequestURI() {
            return path;
        }

        @Override
        public String getServletPath() {
            return decodedPath;
        }

        @Override
        public @Nullable String getPathInfo() {
            return null;
        }

        @Override
        public StringBuffer getRequestURL() {
            String original = super.getRequestURL().toString();
            return new StringBuffer(original.substring(0, original.indexOf(super.getRequestURI()))).append(path);
        }
    }
}
