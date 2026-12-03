package com.example.backend.operator.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.operator.domain.Operator;
import com.example.backend.operator.domain.OperatorId;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

class SignedInOperatorTest {

    private final OperatorAccount account = new OperatorAccount(
            new Operator(new OperatorId(UUID.randomUUID()), new EmailAddress("operator@example.com"), "運営者"),
            "{noop}secret");

    @Test
    void signsInWithTheEmailAddressAsAnOperator() {
        SignedInOperator signedIn = new SignedInOperator(account);

        assertThat(signedIn.getUsername()).isEqualTo("operator@example.com");
        assertThat(signedIn.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_OPERATOR");
    }

    @Test
    void neverPrintsThePasswordHash() {
        assertThat(account.toString()).doesNotContain("secret").contains("operator@example.com");
    }
}
