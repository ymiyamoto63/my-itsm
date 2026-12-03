package com.example.backend.operator.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.operator.domain.Operator;
import com.example.backend.operator.domain.OperatorId;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

class OperatorBootstrapTest {

    private static final String PASSWORD = "first-operator-password";

    private final PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
    private final Map<EmailAddress, OperatorAccount> accounts = new HashMap<>();
    private final Operators operators = new Operators() {
        @Override
        public Optional<OperatorAccount> findByEmail(EmailAddress email) {
            return Optional.ofNullable(accounts.get(email));
        }

        @Override
        public Optional<OperatorAccount> find(OperatorId id) {
            return accounts.values().stream()
                    .filter(account -> account.operator().id().equals(id))
                    .findFirst();
        }

        @Override
        public void insert(EmailAddress email, String displayName, String passwordHash) {
            accounts.put(
                    email,
                    new OperatorAccount(
                            new Operator(new OperatorId(UUID.randomUUID()), email, displayName), passwordHash));
        }

        @Override
        public void setPasswordHash(OperatorId id, String passwordHash) {
            throw new UnsupportedOperationException();
        }
    };

    @Test
    void createsTheConfiguredOperatorOnce() {
        run("operator@example.com", PASSWORD);
        String hash = hashOf("operator@example.com");
        run("operator@example.com", "another-password-here");

        assertThat(accounts).hasSize(1);
        assertThat(hashOf("operator@example.com"))
                .isEqualTo(hash)
                .satisfies(
                        stored -> assertThat(encoder.matches(PASSWORD, stored)).isTrue());
    }

    @Test
    void createsNoOperatorWithoutAnEmailAddress() {
        run(" ", PASSWORD);

        assertThat(accounts).isEmpty();
    }

    @Test
    void refusesToStartWithAnInvalidEmailAddress() {
        assertThatThrownBy(() -> run("not-an-address", PASSWORD))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.operator.email");
    }

    private String hashOf(String email) {
        return Objects.requireNonNull(accounts.get(new EmailAddress(email))).passwordHash();
    }

    private void run(String email, String password) {
        new OperatorBootstrap(operators, encoder, email, password).run(new DefaultApplicationArguments());
    }
}
