package com.example.backend.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

class SignedInUserTest {

    private final SignedInUser signedIn = new SignedInUser(new UserAccount(
            new User(new UserId(UUID.randomUUID()), new EmailAddress("agent@example.com"), "担当者", Role.AGENT),
            "{noop}secret",
            false));

    @Test
    void signsInWithTheEmailAddressAndCarriesTheRole() {
        assertThat(signedIn.getUsername()).isEqualTo("agent@example.com");
        assertThat(signedIn.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_AGENT");
    }

    @Test
    void forgetsThePasswordHashAfterSignIn() {
        assertThat(signedIn.getPassword()).isEqualTo("{noop}secret");

        signedIn.eraseCredentials();

        assertThat(signedIn.getPassword()).isNull();
    }
}
