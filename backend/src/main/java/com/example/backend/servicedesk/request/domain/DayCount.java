package com.example.backend.servicedesk.request.domain;

import com.example.backend.shared.domain.InvalidInputException;

public record DayCount(int days) {

    public static final int MAX = 365;

    public DayCount {
        if (days < 1 || days > MAX) {
            throw new InvalidInputException("days must be 1 to " + MAX);
        }
    }
}
