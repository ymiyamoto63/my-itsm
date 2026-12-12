package com.example.backend.platform.identity;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class CustomerSelfSignUpApiTest extends ApiTest {

    @Test
    @Requirement(id = "R66-1-1", value = "お客様は自分でアカウントを作れない")
    void customersCannotCreateTheirOwnAccounts() {
        RequestPostProcessor admin = signedIn("no-signup.admin@example.com", "管理者", "ADMIN");
        String email = "no-signup" + System.nanoTime() + "@example.com";

        assertThat(get("/api/sign-up", anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(post("/api/sign-up", Map.of("email", email, "displayName", "八郎"), anonymous()))
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(readAll(get("/api/users?q=" + email, admin), "$[*].email")).isEmpty();
        assertThat(mailpit.receivedBy(email)).isEmpty();
    }
}
