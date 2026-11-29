package com.example.backend.identity.application;

import com.example.backend.identity.domain.SetupToken;
import com.example.backend.identity.domain.UserId;
import java.util.Optional;

public interface PasswordSetups {

    void issue(UserId user, SetupToken token);

    Optional<UserId> findUser(SetupToken token);

    void clear(UserId user);
}
