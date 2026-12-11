package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.AccountStatus;
import com.example.backend.platform.identity.domain.ApiToken;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.shared.application.Anyone;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Anyone
public class ApiTokenSignIn {

    private final ApiTokens tokens;
    private final Users users;
    private final Clock clock;

    public ApiTokenSignIn(ApiTokens tokens, Users users, Clock clock) {
        this.tokens = tokens;
        this.users = users;
        this.clock = clock;
    }

    @Transactional
    public Optional<ApiTokenSignedIn> authenticate(String presented) {
        if (!presented.startsWith(ApiToken.PREFIX)) {
            return Optional.empty();
        }
        return tokens.use(new SecretToken(presented), clock.instant())
                .flatMap(use -> users.findAccountById(use.user())
                        .filter(account -> account.status() == AccountStatus.ACTIVE)
                        .map(account -> new ApiTokenSignedIn(new SignedInUser(account), use.scope())));
    }
}
