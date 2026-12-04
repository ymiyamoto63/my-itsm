package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.UserId;
import java.time.Duration;
import java.util.Optional;

public interface PasswordSetups {

    void issue(UserId user, SecretToken token, Duration validity);

    Optional<UserId> findUser(SecretToken token);

    void clear(UserId user);
}
