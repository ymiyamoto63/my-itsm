package com.example.backend.identity.application;

import com.example.backend.identity.domain.ApiToken;
import com.example.backend.identity.domain.ApiTokenId;
import com.example.backend.identity.domain.SecretToken;
import com.example.backend.identity.domain.UserId;
import java.util.List;
import java.util.Optional;

public interface ApiTokens {

    List<ApiToken> findByUser(UserId user);

    ApiToken insert(UserId user, String name, SecretToken secret);

    boolean delete(UserId user, ApiTokenId id);

    Optional<UserId> use(SecretToken presented);
}
