package com.example.backend.request.application;

import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.SavedFilter;
import com.example.backend.request.domain.SavedFilterDraft;
import com.example.backend.request.domain.SavedFilterId;
import java.util.List;
import java.util.Optional;

public interface SavedFilters {

    List<SavedFilter> findVisibleTo(UserId viewer);

    Optional<SavedFilter> find(SavedFilterId id);

    SavedFilterId insert(UserId owner, SavedFilterDraft draft);

    void update(SavedFilterId id, SavedFilterDraft draft);

    void delete(SavedFilterId id);
}
