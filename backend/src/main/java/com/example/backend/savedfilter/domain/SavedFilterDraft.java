package com.example.backend.savedfilter.domain;

import com.example.backend.request.domain.QueueFilter;
import com.example.backend.shared.domain.Text;

public record SavedFilterDraft(String name, boolean shared, QueueFilter filter) {

    public static final int NAME_LIMIT = 60;

    public SavedFilterDraft {
        name = Text.required(name, "filter name", NAME_LIMIT);
    }
}
