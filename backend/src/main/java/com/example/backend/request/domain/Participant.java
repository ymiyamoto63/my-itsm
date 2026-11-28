package com.example.backend.request.domain;

import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;

public record Participant(UserId id, String displayName) {

    public static Participant of(User user) {
        return new Participant(user.id(), user.displayName());
    }
}
