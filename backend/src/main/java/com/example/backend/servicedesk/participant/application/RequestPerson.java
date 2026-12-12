package com.example.backend.servicedesk.participant.application;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import org.jspecify.annotations.Nullable;

public record RequestPerson(@Nullable UserId account, String name) {

    static RequestPerson of(Participant participant) {
        return new RequestPerson(participant.id(), participant.displayName());
    }

    static RequestPerson of(EmailAddress email) {
        return new RequestPerson(null, email.value());
    }
}
