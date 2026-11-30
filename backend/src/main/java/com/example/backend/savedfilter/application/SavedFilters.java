package com.example.backend.savedfilter.application;

import com.example.backend.identity.domain.UserId;
import com.example.backend.savedfilter.domain.SavedFilter;
import com.example.backend.savedfilter.domain.SavedFilterDraft;
import com.example.backend.savedfilter.domain.SavedFilterId;
import java.util.List;
import java.util.Optional;

public interface SavedFilters {

    List<SavedFilter> findVisibleTo(UserId viewer);

    Optional<SavedFilter> find(SavedFilterId id);

    SavedFilterId insert(UserId owner, SavedFilterDraft draft);

    void update(SavedFilterId id, SavedFilterDraft draft);

    void delete(SavedFilterId id);
}
