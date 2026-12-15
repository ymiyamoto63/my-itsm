package com.example.backend.servicedesk.request.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.SearchTerms;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record CustomerRequestFilter(View view, @Nullable UUID group, Progress progress, SearchTerms text, int limit) {

    public static final int MAX_LIMIT = 100;

    public enum View {
        MINE,
        ORGANIZATION
    }

    public enum Progress {
        ALL,
        OPEN,
        DONE
    }

    public CustomerRequestFilter {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new InvalidInputException("limit must be from 1 to " + MAX_LIMIT);
        }
        if (view == View.MINE) {
            group = null;
        }
    }
}
