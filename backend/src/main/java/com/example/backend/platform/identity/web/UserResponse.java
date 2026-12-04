package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import java.util.UUID;

record UserResponse(UUID id, String email, String displayName, Role role) {

    static UserResponse of(User user) {
        return new UserResponse(user.id().value(), user.email().value(), user.displayName(), user.role());
    }
}
