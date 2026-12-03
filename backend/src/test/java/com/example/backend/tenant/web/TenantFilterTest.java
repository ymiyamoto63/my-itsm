package com.example.backend.tenant.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.tenant.application.CurrentTenant;
import com.example.backend.tenant.application.Tenants;
import com.example.backend.tenant.domain.Tenant;
import com.example.backend.tenant.domain.TenantId;
import com.example.backend.tenant.domain.TenantName;
import com.example.backend.tenant.domain.TenantSlug;
import com.example.backend.tenant.domain.TenantStatus;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class TenantFilterTest {

    private static final Tenant ACME = tenant("acme", TenantStatus.ACTIVE);
    private static final Tenant PAUSED = tenant("paused", TenantStatus.SUSPENDED);
    private static final List<Tenant> ALL = List.of(ACME, PAUSED);

    private final Tenants tenants = new Tenants() {
        @Override
        public Optional<Tenant> findActiveBySlug(TenantSlug slug) {
            return active().stream()
                    .filter(tenant -> tenant.slug().equals(slug))
                    .findFirst();
        }

        @Override
        public Optional<Tenant> find(TenantId id) {
            return ALL.stream().filter(tenant -> tenant.id().equals(id)).findFirst();
        }

        @Override
        public List<Tenant> active() {
            return ALL.stream().filter(Tenant::isActive).toList();
        }

        @Override
        public List<Tenant> all() {
            return ALL;
        }

        @Override
        public Optional<Tenant> create(TenantSlug slug, TenantName name) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void renameCurrent(TenantName name) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean setStatus(TenantId id, TenantStatus status) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean deleteSuspended(TenantId id) {
            throw new UnsupportedOperationException();
        }
    };

    private final AtomicReference<@Nullable HttpServletRequest> passed = new AtomicReference<>();
    private final AtomicReference<Optional<TenantId>> tenantWhilePassing = new AtomicReference<>(Optional.empty());

    @Test
    void aPathPrefixSelectsTheTenantAndIsRemovedFromThePath() throws Exception {
        MockHttpServletResponse response = filter("", request("localhost", "/t/acme/api/requests/IT-1"));

        assertThat(response.getStatus()).isEqualTo(200);
        HttpServletRequest seen = passedRequest();
        assertThat(seen.getRequestURI()).isEqualTo("/api/requests/IT-1");
        assertThat(seen.getServletPath()).isEqualTo("/api/requests/IT-1");
        assertThat(seen.getRequestURL()).hasToString("http://localhost:8080/api/requests/IT-1");
        assertThat(tenantWhilePassing.get()).contains(ACME.id());
        assertThat(CurrentTenant.get()).isEmpty();
    }

    @Test
    void anUnknownOrMalformedTenantInThePathFindsNothing() throws Exception {
        assertThat(filter("", request("localhost", "/t/other/api/requests")).getStatus())
                .isEqualTo(404);
        assertThat(filter("", request("localhost", "/t/ACME/api/requests")).getStatus())
                .isEqualTo(404);
        assertThat(passed.get()).isNull();
    }

    @Test
    void aSuspendedTenantFindsNothing() throws Exception {
        assertThat(filter("", request("localhost", "/t/paused/api/requests")).getStatus())
                .isEqualTo(404);
        assertThat(filter("desk.example.com", request("paused.desk.example.com", "/api/requests"))
                        .getStatus())
                .isEqualTo(404);
        assertThat(passed.get()).isNull();
    }

    @Test
    void theOperatorApiIsServedOnlyWithoutATenant() throws Exception {
        assertThat(filter("", request("localhost", "/api/operator/tenants")).getStatus())
                .isEqualTo(200);
        assertThat(tenantWhilePassing.get()).isEmpty();
        assertThat(filter("desk.example.com", request("desk.example.com", "/api/operator/tenants"))
                        .getStatus())
                .isEqualTo(200);
        assertThat(tenantWhilePassing.get()).isEmpty();

        assertThat(filter("", request("localhost", "/t/acme/api/operator/tenants"))
                        .getStatus())
                .isEqualTo(404);
        assertThat(filter("desk.example.com", request("acme.desk.example.com", "/api/operator/tenants"))
                        .getStatus())
                .isEqualTo(404);
        assertThat(passed.get()).isNull();
    }

    @Test
    void theApiWithoutATenantFindsNothingButOtherPathsPass() throws Exception {
        assertThat(filter("", request("localhost", "/api/requests")).getStatus())
                .isEqualTo(404);
        assertThat(passed.get()).isNull();

        assertThat(filter("", request("localhost", "/api/context")).getStatus()).isEqualTo(200);
        assertThat(tenantWhilePassing.get()).isEmpty();
        assertThat(filter("", request("localhost", "/actuator/health")).getStatus())
                .isEqualTo(200);
        assertThat(passedRequest().getRequestURI()).isEqualTo("/actuator/health");
        assertThat(tenantWhilePassing.get()).isEmpty();
    }

    @Test
    void withADomainTheHostSelectsTheTenantAndThePathIsKept() throws Exception {
        MockHttpServletResponse response = filter("desk.example.com", request("acme.desk.example.com", "/api/me"));

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(passedRequest().getRequestURI()).isEqualTo("/api/me");
        assertThat(tenantWhilePassing.get()).contains(ACME.id());
    }

    @Test
    void withADomainAPathPrefixDoesNotSelectATenant() throws Exception {
        assertThat(filter("desk.example.com", request("desk.example.com", "/t/acme/api/me"))
                        .getStatus())
                .isEqualTo(200);
        assertThat(passedRequest().getRequestURI()).isEqualTo("/t/acme/api/me");
        assertThat(tenantWhilePassing.get()).isEmpty();
        assertThat(filter("desk.example.com", request("other.desk.example.com", "/api/me"))
                        .getStatus())
                .isEqualTo(404);
        assertThat(filter("desk.example.com", request("desk.example.com", "/api/me"))
                        .getStatus())
                .isEqualTo(404);
    }

    @Test
    void theTenantOfAnEarlierWorkIsRestoredAfterwards() throws Exception {
        TenantId earlier = new TenantId(UUID.randomUUID());
        try (var _ = CurrentTenant.enter(earlier)) {
            filter("", request("localhost", "/t/acme/api/me"));

            assertThat(CurrentTenant.get()).contains(earlier);
        }
    }

    @Test
    void anAsynchronousDispatchContinuesInTheTenantOfItsRequest() throws Exception {
        assertThat(new TenantFilter(provider(), "").shouldNotFilterAsyncDispatch())
                .isFalse();
        filter("", request("localhost", "/t/acme/api/updates"));
        HttpServletRequest started = passedRequest();
        MockHttpServletRequest dispatch = request("localhost", started.getRequestURI());
        dispatch.setDispatcherType(DispatcherType.ASYNC);
        started.getAttributeNames()
                .asIterator()
                .forEachRemaining(name -> dispatch.setAttribute(name, started.getAttribute(name)));

        assertThat(filter("", dispatch).getStatus()).isEqualTo(200);
        assertThat(passedRequest().getRequestURI()).isEqualTo("/api/updates");
        assertThat(tenantWhilePassing.get()).contains(ACME.id());
    }

    @Test
    void anAsynchronousDispatchWithoutATenantStaysWithoutOne() throws Exception {
        MockHttpServletRequest dispatch = request("localhost", "/actuator/health");
        dispatch.setDispatcherType(DispatcherType.ASYNC);

        assertThat(filter("", dispatch).getStatus()).isEqualTo(200);
        assertThat(tenantWhilePassing.get()).isEmpty();
    }

    @Test
    void anEncodedAddressIsJudgedAsItIsDecoded() throws Exception {
        assertThat(filter("", request("localhost", "/%61pi/requests")).getStatus())
                .isEqualTo(404);
        assertThat(filter("", request("localhost", "/t/%61cme/api/requests")).getStatus())
                .isEqualTo(404);
        assertThat(passed.get()).isNull();

        filter("", request("localhost", "/t/acme/api/labels/%E3%81%82"));

        assertThat(passedRequest().getRequestURI()).isEqualTo("/api/labels/%E3%81%82");
        assertThat(passedRequest().getServletPath()).isEqualTo("/api/labels/あ");
        assertThat(passedRequest().getPathInfo()).isNull();
    }

    @Test
    void workWithoutATenantRunsWithoutTheTenantOfTheThread() throws Exception {
        TenantId earlier = new TenantId(UUID.randomUUID());
        try (var _ = CurrentTenant.enter(earlier)) {
            filter("", request("localhost", "/actuator/health"));

            assertThat(CurrentTenant.get()).contains(earlier);
        }

        assertThat(tenantWhilePassing.get()).isEmpty();
    }

    private ObjectProvider<Tenants> provider() {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        beans.addBean("tenants", tenants);
        return beans.getBeanProvider(Tenants.class);
    }

    private MockHttpServletResponse filter(String domain, MockHttpServletRequest request) throws Exception {
        passed.set(null);
        MockHttpServletResponse response = new MockHttpServletResponse();
        new TenantFilter(provider(), domain).doFilter(request, response, new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res)
                    throws IOException {
                passed.set((HttpServletRequest) req);
                tenantWhilePassing.set(CurrentTenant.get());
            }
        });
        return response;
    }

    private HttpServletRequest passedRequest() {
        return Objects.requireNonNull(passed.get());
    }

    private static MockHttpServletRequest request(String host, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setServerName(host);
        request.setServerPort(8080);
        return request;
    }

    private static Tenant tenant(String slug, TenantStatus status) {
        return new Tenant(
                new TenantId(UUID.randomUUID()), new TenantSlug(slug), new TenantName(slug), status, Instant.EPOCH);
    }
}
