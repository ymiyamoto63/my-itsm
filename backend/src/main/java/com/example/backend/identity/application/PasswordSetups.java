package com.example.backend.identity.application;

import com.example.backend.identity.domain.SetupToken;
import com.example.backend.identity.domain.UserId;
import java.time.Duration;
import java.util.Optional;

public interface PasswordSetups {

    void issue(UserId user, SetupToken token, Duration validity);

    Optional<UserId> findUser(SetupToken token);

    void clear(UserId user);
}
