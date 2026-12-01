package com.example.backend.change.domain;

import com.example.backend.shared.domain.InvalidInputException;

public record ChangeRecord(ChangeType type, String rollbackPlan) {

    public static final int MAX_LENGTH = 10_000;

    public ChangeRecord {
        rollbackPlan = rollbackPlan.strip();
        if (rollbackPlan.length() > MAX_LENGTH) {
            throw new InvalidInputException("a rollback plan fits in " + MAX_LENGTH + " characters");
        }
    }
}
