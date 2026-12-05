package com.example.backend.servicedesk.link.domain;

import com.example.backend.platform.itservice.domain.WorkCategory;

public enum LinkKind {
    RELATES,
    DUPLICATES,
    BLOCKS,
    CAUSED_BY,
    FIXED_BY;

    public boolean fits(WorkCategory from, WorkCategory to) {
        return switch (this) {
            case RELATES, DUPLICATES, BLOCKS -> true;
            case CAUSED_BY -> from == WorkCategory.INCIDENT && to == WorkCategory.PROBLEM;
            case FIXED_BY -> from == WorkCategory.PROBLEM && to == WorkCategory.CHANGE;
        };
    }

    public boolean isOnlyOneFromARequest() {
        return this == CAUSED_BY || this == FIXED_BY;
    }
}
