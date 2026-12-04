package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.domain.Participant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record ParticipantResponse(UUID id, String displayName) {

    static ParticipantResponse of(Participant participant) {
        return new ParticipantResponse(participant.id().value(), participant.displayName());
    }

    static @Nullable ParticipantResponse ofNullable(@Nullable Participant participant) {
        return participant == null ? null : of(participant);
    }
}
