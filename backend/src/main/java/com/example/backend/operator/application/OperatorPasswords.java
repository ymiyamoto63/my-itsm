package com.example.backend.operator.application;

import com.example.backend.identity.domain.NewPassword;
import com.example.backend.operator.domain.OperatorId;
import com.example.backend.shared.application.OperatorOnly;
import com.example.backend.shared.domain.InvalidInputException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@OperatorOnly
public class OperatorPasswords {

    private final Operators operators;
    private final PasswordEncoder encoder;

    public OperatorPasswords(Operators operators, PasswordEncoder encoder) {
        this.operators = operators;
        this.encoder = encoder;
    }

    @Transactional
    public OperatorAccount change(OperatorId id, String currentPassword, NewPassword password) {
        OperatorAccount account = operators.find(id).orElseThrow();
        if (!encoder.matches(currentPassword, account.passwordHash())) {
            throw new InvalidInputException("the current password is wrong");
        }
        operators.setPasswordHash(id, encoder.encode(password.value()));
        return operators.find(id).orElseThrow();
    }
}
