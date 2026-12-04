package com.example.backend.servicedesk.savedfilter.web;

import com.example.backend.servicedesk.savedfilter.domain.SavedFilterDraft;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

record SavedFilterRequest(
        @NotNull String name,
        boolean shared,
        @NotNull @Valid QueueFilterBody filter) {

    SavedFilterDraft toDraft() {
        return new SavedFilterDraft(name, shared, filter.toFilter());
    }
}
