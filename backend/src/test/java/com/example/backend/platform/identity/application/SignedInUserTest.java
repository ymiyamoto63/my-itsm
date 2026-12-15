package com.example.backend.platform.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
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

    @Test
    @Requirement(id = "R69-0-154")
    void staysValidOnlyWhileThePasswordIsTheSameAndTheAccountIsActive() {
        User user = signedIn.user();
        signedIn.eraseCredentials();

        assertThat(signedIn.isStillValidFor(new UserAccount(user, "{noop}secret", false)))
                .isTrue();
        assertThat(signedIn.isStillValidFor(new UserAccount(user, "{noop}changed", false)))
                .isFalse();
        assertThat(signedIn.isStillValidFor(new UserAccount(user, "{noop}secret", true)))
                .isFalse();
        assertThat(signedIn.isStillValidFor(new UserAccount(user, null, false))).isFalse();
    }
}
