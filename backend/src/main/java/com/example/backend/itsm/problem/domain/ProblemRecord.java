package com.example.backend.itsm.problem.domain;

import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.shared.domain.InvalidInputException;
import org.jspecify.annotations.Nullable;

public record ProblemRecord(
        String rootCause,
        String workaround,
        boolean knownError,
        @Nullable RequestKey fixChange) {

    public static final int MAX_LENGTH = 10_000;
    public static final ProblemRecord BLANK = new ProblemRecord("", "", false, null);

    public ProblemRecord {
        rootCause = rootCause.strip();
        workaround = workaround.strip();
        if (rootCause.length() > MAX_LENGTH || workaround.length() > MAX_LENGTH) {
            throw new InvalidInputException("a root cause and a workaround fit in " + MAX_LENGTH + " characters");
        }
        if (knownError && workaround.isEmpty()) {
            throw new InvalidInputException("a known error needs a workaround");
        }
    }
}
