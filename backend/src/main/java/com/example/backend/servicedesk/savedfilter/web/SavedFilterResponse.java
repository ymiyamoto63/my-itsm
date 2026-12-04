package com.example.backend.servicedesk.savedfilter.web;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.savedfilter.domain.SavedFilter;
import java.util.UUID;

record SavedFilterResponse(UUID id, String name, boolean shared, Person owner, boolean mine, QueueFilterBody filter) {

    record Person(UUID id, String displayName) {}

    static SavedFilterResponse of(SavedFilter filter, User viewer) {
        return new SavedFilterResponse(
                filter.id().value(),
                filter.draft().name(),
                filter.draft().shared(),
                new Person(filter.owner().id().value(), filter.owner().displayName()),
                filter.isOwnedBy(viewer),
                QueueFilterBody.of(filter.draft().filter()));
    }
}
