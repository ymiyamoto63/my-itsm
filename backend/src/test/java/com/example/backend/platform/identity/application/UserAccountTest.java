package com.example.backend.platform.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.AccountStatus;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserAccountTest {

    private final User user =
            new User(new UserId(UUID.randomUUID()), new EmailAddress("agent@example.com"), "担当者", Role.AGENT);

    @Test
    @Requirement(id = "R69-0-151")
    void isInvitedUntilAPasswordIsSet() {
        assertThat(new UserAccount(user, null, false).status()).isEqualTo(AccountStatus.INVITED);
        assertThat(new UserAccount(user, "{noop}secret", false).status()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void deactivationWinsOverThePassword() {
        assertThat(new UserAccount(user, "{noop}secret", true).status()).isEqualTo(AccountStatus.DEACTIVATED);
        assertThat(new UserAccount(user, null, true).status()).isEqualTo(AccountStatus.DEACTIVATED);
    }

    @Test
    @Requirement(id = "R69-0-154")
    void onlyActiveAccountsCanSignIn() {
        assertThat(new SignedInUser(new UserAccount(user, "{noop}secret", false)).isEnabled())
                .isTrue();
        assertThat(new SignedInUser(new UserAccount(user, null, false)).isEnabled())
                .isFalse();
        assertThat(new SignedInUser(new UserAccount(user, "{noop}secret", true)).isEnabled())
                .isFalse();
    }

    @Test
    void neverPrintsThePasswordHash() {
        assertThat(new UserAccount(user, "{noop}secret", false).toString())
                .doesNotContain("secret")
                .contains("status=ACTIVE");
    }
}
