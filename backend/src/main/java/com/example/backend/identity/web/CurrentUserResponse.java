package com.example.backend.identity.web;

import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import java.util.UUID;

record CurrentUserResponse(UUID id, String email, String displayName, Role role) {

    static CurrentUserResponse of(User user) {
        return new CurrentUserResponse(user.id().value(), user.email().value(), user.displayName(), user.role());
    }
}
