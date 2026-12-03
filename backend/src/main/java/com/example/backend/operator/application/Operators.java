package com.example.backend.operator.application;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.operator.domain.OperatorId;
import java.util.Optional;

public interface Operators {

    Optional<OperatorAccount> findByEmail(EmailAddress email);

    Optional<OperatorAccount> find(OperatorId id);

    void insert(EmailAddress email, String displayName, String passwordHash);

    void setPasswordHash(OperatorId id, String passwordHash);
}
