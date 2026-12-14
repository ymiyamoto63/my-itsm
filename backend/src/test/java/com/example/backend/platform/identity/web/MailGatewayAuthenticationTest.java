package com.example.backend.platform.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

class MailGatewayAuthenticationTest {

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Requirement(id = "R69-0-251")
    void theConfiguredBearerTokenSignsInTheMailGateway() throws Exception {
        Authentication authentication = authenticate("secret", "Bearer secret");

        assertThat(authentication)
                .isNotNull()
                .extracting(Authentication::getAuthorities)
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.collection(GrantedAuthority.class))
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_MAIL_GATEWAY");
    }

    @Test
    void anyOtherRequestStaysAnonymous() throws Exception {
        assertThat(authenticate("secret", null)).isNull();
        assertThat(authenticate("secret", "Bearer wrong")).isNull();
        assertThat(authenticate("secret", "Basic secret")).isNull();
        assertThat(authenticate("secret", "secret")).isNull();
    }

    @Test
    void withoutAConfiguredTokenNobodySignsIn() throws Exception {
        assertThat(authenticate("", "Bearer ")).isNull();
    }

    @Test
    void theRequestAlwaysContinues() throws Exception {
        MockFilterChain chain = new MockFilterChain();

        new MailGatewayAuthentication("secret")
                .doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNotNull();
    }

    private static @Nullable Authentication authenticate(String token, @Nullable String header) throws Exception {
        SecurityContextHolder.clearContext();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/inbound-mail");
        if (header != null) {
            request.addHeader("Authorization", header);
        }
        new MailGatewayAuthentication(token).doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        return SecurityContextHolder.getContext().getAuthentication();
    }
}
