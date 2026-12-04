package com.example.backend.platform.identity.domain;

public record Participant(UserId id, String displayName) {

    public static Participant of(User user) {
        return new Participant(user.id(), user.displayName());
    }
}
