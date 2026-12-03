package com.example.backend.operator.application;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.NewPassword;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
class OperatorBootstrap implements ApplicationRunner {

    private final Operators operators;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;

    OperatorBootstrap(
            Operators operators,
            PasswordEncoder encoder,
            @Value("${app.operator.email:}") String email,
            @Value("${app.operator.password:}") String password) {
        this.operators = operators;
        this.encoder = encoder;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (email.isBlank()) {
            return;
        }
        EmailAddress address = EmailAddress.parse(email)
                .orElseThrow(() -> new IllegalStateException("app.operator.email is not an email address"));
        if (operators.findByEmail(address).isEmpty()) {
            operators.insert(address, "運営者", encoder.encode(new NewPassword(password).value()));
        }
    }
}
