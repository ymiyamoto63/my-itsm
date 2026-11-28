package com.example.backend.request.web;

import com.example.backend.request.domain.RequestKey;
import org.jspecify.annotations.Nullable;

record ProblemRequest(@Nullable String problem) {

    @Nullable
    RequestKey key() {
        return problem == null ? null : RequestKey.parse(problem);
    }
}
