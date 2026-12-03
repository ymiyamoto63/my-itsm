package com.example.backend.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.tenant.EndpointSweep.Endpoint;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class OperatorBoundaryTest extends ApiTest {

    private static final String PASSWORD = "operator-password";

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Autowired
    private PasswordEncoder encoder;

    @Test
    void anOperatorSessionIsWorthNothingInsideATenant() {
        MockHttpSession session = operatorSession();
        RequestPostProcessor operatorInTheTenant = request -> {
            request.setSession(session);
            return request;
        };

        List<String> different = new ArrayList<>();
        for (Endpoint endpoint : endpoints()) {
            int anonymous = status(EndpointSweep.call(mvc, endpoint, anonymous()));
            int operator = status(EndpointSweep.call(mvc, endpoint, operatorInTheTenant));
            if (anonymous != operator) {
                different.add(endpoint + " " + anonymous + " -> " + operator);
            }
        }

        assertThat(different)
                .as("endpoints inside a tenant that answer an operator differently from someone signed out")
                .isEmpty();
    }

    @Test
    void aTenantSessionIsWorthNothingWhereNoTenantIsChosen() {
        RequestPostProcessor admin = signedIn("boundary.admin@example.com", "管理者", "ADMIN");
        RequestPostProcessor adminAtTheRoot =
                request -> atTheRoot().postProcessRequest(admin.postProcessRequest(request));

        List<Endpoint> forOperators = endpoints().stream()
                .filter(endpoint -> endpoint.pattern().startsWith("/api/operator/"))
                .toList();
        assertThat(forOperators).isNotEmpty();

        List<String> different = new ArrayList<>();
        for (Endpoint endpoint : forOperators) {
            int anonymous = status(EndpointSweep.call(mvc, endpoint, atTheRoot()));
            int signedIn = status(EndpointSweep.call(mvc, endpoint, adminAtTheRoot));
            if (anonymous != signedIn) {
                different.add(endpoint + " " + anonymous + " -> " + signedIn);
            }
        }

        assertThat(different)
                .as("operator endpoints that answer a tenant's admin differently from someone signed out")
                .isEmpty();
    }

    private List<Endpoint> endpoints() {
        return EndpointSweep.endpoints(
                mappings, (name, before) -> UUID.randomUUID().toString());
    }

    private static int status(MvcTestResult result) {
        return result.getResponse().getStatus();
    }

    private MockHttpSession operatorSession() {
        String email = "boundary.operator." + UUID.randomUUID() + "@example.com";
        jdbc.sql("INSERT INTO operators (email, display_name, password_hash) VALUES (:email, '運営者', :hash)")
                .param("email", email)
                .param("hash", encoder.encode(PASSWORD))
                .update();
        MvcTestResult signIn = mvc.post()
                .uri("/api/operator/auth/login")
                .with(atTheRoot())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("email", email)
                .param("password", PASSWORD)
                .with(csrf())
                .exchange();
        assertThat(signIn).hasStatus(HttpStatus.NO_CONTENT);
        return (MockHttpSession) Objects.requireNonNull(signIn.getRequest().getSession(false));
    }

    private static RequestPostProcessor atTheRoot() {
        return request -> {
            request.setServerName(TENANT_DOMAIN);
            return request;
        };
    }
}
