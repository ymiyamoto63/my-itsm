package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.domain.AccountStatus;
import com.example.backend.platform.identity.domain.Role;
import java.util.UUID;

record AccountResponse(UUID id, String email, String displayName, Role role, AccountStatus status) {

    static AccountResponse of(UserAccount account) {
        return new AccountResponse(
                account.user().id().value(),
                account.user().email().value(),
                account.user().displayName(),
                account.user().role(),
                account.status());
    }
}
