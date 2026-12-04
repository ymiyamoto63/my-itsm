package com.example.backend.platform.organization.web;

import com.example.backend.platform.identity.domain.User;
import java.util.UUID;

record MemberResponse(UUID id, String email, String displayName) {

    static MemberResponse of(User user) {
        return new MemberResponse(user.id().value(), user.email().value(), user.displayName());
    }
}
