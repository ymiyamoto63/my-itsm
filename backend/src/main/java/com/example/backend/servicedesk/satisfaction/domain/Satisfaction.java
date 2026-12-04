package com.example.backend.servicedesk.satisfaction.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.time.Instant;

public record Satisfaction(int rating, String comment, Instant ratedAt) {

    public static final int LOWEST = 1;
    public static final int HIGHEST = 5;

    public Satisfaction {
        if (rating < LOWEST || rating > HIGHEST) {
            throw new InvalidInputException("a rating is from " + LOWEST + " to " + HIGHEST);
        }
        comment = Text.optional(comment, "comment", 1000);
    }
}
