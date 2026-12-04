package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.AccountStatus;
import com.example.backend.platform.identity.domain.ApiToken;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.shared.application.Anyone;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Anyone
public class ApiTokenSignIn {

    private final ApiTokens tokens;
    private final Users users;

    public ApiTokenSignIn(ApiTokens tokens, Users users) {
        this.tokens = tokens;
        this.users = users;
    }

    @Transactional
    public Optional<SignedInUser> authenticate(String presented) {
        if (!presented.startsWith(ApiToken.PREFIX)) {
            return Optional.empty();
        }
        return tokens.use(new SecretToken(presented))
                .flatMap(users::findAccountById)
                .filter(account -> account.status() == AccountStatus.ACTIVE)
                .map(SignedInUser::new);
    }
}
