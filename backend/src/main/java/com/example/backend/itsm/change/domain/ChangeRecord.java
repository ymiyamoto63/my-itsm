package com.example.backend.itsm.change.domain;

import com.example.backend.shared.domain.InvalidInputException;
import org.jspecify.annotations.Nullable;

public record ChangeRecord(
        ChangeType type,
        @Nullable ChangePlan plan,
        String rollbackPlan,
        @Nullable ChangeReview review) {

    public static final int MAX_LENGTH = 10_000;

    public ChangeRecord {
        rollbackPlan = rollbackPlan.strip();
        if (rollbackPlan.length() > MAX_LENGTH) {
            throw new InvalidInputException("a rollback plan fits in " + MAX_LENGTH + " characters");
        }
    }
}
