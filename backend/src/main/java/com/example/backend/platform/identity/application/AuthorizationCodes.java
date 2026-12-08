package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.AuthorizationCode;
import com.example.backend.platform.identity.domain.SecretToken;
import java.util.Optional;

public interface AuthorizationCodes {

    void insert(SecretToken code, AuthorizationCode issued);

    Optional<AuthorizationCode> take(SecretToken presented);
}
