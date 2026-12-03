package com.example.backend.serviceaccount.web;

import com.example.backend.identity.domain.User;
import java.util.UUID;

record MemberResponse(UUID id, String email, String displayName) {

    static MemberResponse of(User user) {
        return new MemberResponse(user.id().value(), user.email().value(), user.displayName());
    }
}
