package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.AccountStatus;
import com.example.backend.platform.identity.domain.User;
import org.jspecify.annotations.Nullable;

public record UserAccount(User user, @Nullable String passwordHash, boolean deactivated) {

    public AccountStatus status() {
        if (deactivated) {
            return AccountStatus.DEACTIVATED;
        }
        return passwordHash == null ? AccountStatus.INVITED : AccountStatus.ACTIVE;
    }

    @Override
    public String toString() {
        return "UserAccount[user=" + user + ", status=" + status() + "]";
    }
}
