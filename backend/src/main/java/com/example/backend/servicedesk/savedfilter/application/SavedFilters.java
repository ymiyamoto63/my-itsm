package com.example.backend.servicedesk.savedfilter.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.savedfilter.domain.SavedFilter;
import com.example.backend.servicedesk.savedfilter.domain.SavedFilterDraft;
import com.example.backend.servicedesk.savedfilter.domain.SavedFilterId;
import java.util.List;
import java.util.Optional;

public interface SavedFilters {

    List<SavedFilter> findVisibleTo(UserId viewer);

    Optional<SavedFilter> find(SavedFilterId id);

    SavedFilterId insert(UserId owner, SavedFilterDraft draft);

    void update(SavedFilterId id, SavedFilterDraft draft);

    void delete(SavedFilterId id);
}
