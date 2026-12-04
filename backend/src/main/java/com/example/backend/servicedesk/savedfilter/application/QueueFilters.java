package com.example.backend.servicedesk.savedfilter.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.savedfilter.domain.SavedFilter;
import com.example.backend.servicedesk.savedfilter.domain.SavedFilterDraft;
import com.example.backend.servicedesk.savedfilter.domain.SavedFilterId;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class QueueFilters {

    private final SavedFilters filters;

    public QueueFilters(SavedFilters filters) {
        this.filters = filters;
    }

    @Transactional(readOnly = true)
    public List<SavedFilter> list(User viewer) {
        return filters.findVisibleTo(viewer.id());
    }

    @Transactional
    public SavedFilter create(User owner, SavedFilterDraft draft) {
        return get(owner, filters.insert(owner.id(), draft));
    }

    @Transactional
    public SavedFilter update(User owner, SavedFilterId id, SavedFilterDraft draft) {
        filters.update(owned(owner, id).id(), draft);
        return get(owner, id);
    }

    @Transactional
    public void delete(User owner, SavedFilterId id) {
        filters.delete(owned(owner, id).id());
    }

    private SavedFilter get(User viewer, SavedFilterId id) {
        return filters.find(id)
                .filter(filter -> filter.isVisibleTo(viewer))
                .orElseThrow(() -> new NotFoundException("no saved filter " + id.value()));
    }

    private SavedFilter owned(User owner, SavedFilterId id) {
        SavedFilter filter = get(owner, id);
        if (!filter.isOwnedBy(owner)) {
            throw new ForbiddenException("only the owner can change a saved filter");
        }
        return filter;
    }
}
