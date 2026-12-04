package com.example.backend.platform.identity.domain;

public record User(UserId id, EmailAddress email, String displayName, Role role) {

    public String nameWithEmail() {
        return displayName + " <" + email.value() + ">";
    }
}
