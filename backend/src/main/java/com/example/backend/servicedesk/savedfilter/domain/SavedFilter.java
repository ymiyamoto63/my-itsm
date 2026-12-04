package com.example.backend.servicedesk.savedfilter.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;

public record SavedFilter(SavedFilterId id, Participant owner, SavedFilterDraft draft) {

    public boolean isOwnedBy(User viewer) {
        return owner.id().equals(viewer.id());
    }

    public boolean isVisibleTo(User viewer) {
        return draft.shared() || isOwnedBy(viewer);
    }
}
