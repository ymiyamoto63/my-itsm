package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.ApiToken;
import com.example.backend.platform.identity.domain.ApiTokenId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.Text;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class ApiTokenSettings {

    public static final int MAX_TOKENS = 10;
    static final int NAME_LIMIT = 100;

    private final ApiTokens tokens;

    public ApiTokenSettings(ApiTokens tokens) {
        this.tokens = tokens;
    }

    @Transactional(readOnly = true)
    public List<ApiToken> list(User owner) {
        return tokens.findByUser(owner.id());
    }

    @Transactional
    public IssuedApiToken issue(User owner, String name) {
        String label = Text.required(name, "name", NAME_LIMIT);
        if (tokens.findByUser(owner.id()).size() >= MAX_TOKENS) {
            throw new InvalidInputException("a user has at most " + MAX_TOKENS + " API tokens");
        }
        SecretToken secret = ApiToken.newSecret();
        return new IssuedApiToken(tokens.insert(owner.id(), label, secret), secret);
    }

    @Transactional
    public void revoke(User owner, ApiTokenId id) {
        if (!tokens.delete(owner.id(), id)) {
            throw new NotFoundException("no API token " + id.value());
        }
    }
}
