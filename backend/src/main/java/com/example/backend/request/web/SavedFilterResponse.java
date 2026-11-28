package com.example.backend.request.web;

import com.example.backend.identity.domain.User;
import com.example.backend.request.domain.SavedFilter;
import java.util.UUID;

record SavedFilterResponse(
        UUID id, String name, boolean shared, ParticipantResponse owner, boolean mine, QueueFilterBody filter) {

    static SavedFilterResponse of(SavedFilter filter, User viewer) {
        return new SavedFilterResponse(
                filter.id().value(),
                filter.draft().name(),
                filter.draft().shared(),
                ParticipantResponse.of(filter.owner()),
                filter.isOwnedBy(viewer),
                QueueFilterBody.of(filter.draft().filter()));
    }
}
