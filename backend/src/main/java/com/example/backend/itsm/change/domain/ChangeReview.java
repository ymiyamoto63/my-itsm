package com.example.backend.itsm.change.domain;

import com.example.backend.shared.domain.InvalidInputException;

public record ChangeReview(ChangeResult result, String notes) {

    public ChangeReview {
        notes = notes.strip();
        if (notes.length() > ChangeRecord.MAX_LENGTH) {
            throw new InvalidInputException("a review fits in " + ChangeRecord.MAX_LENGTH + " characters");
        }
        if (result != ChangeResult.SUCCESS && notes.isEmpty()) {
            throw new InvalidInputException("a change that did not fully succeed needs a review");
        }
    }
}
