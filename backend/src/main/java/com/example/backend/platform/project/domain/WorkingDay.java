package com.example.backend.platform.project.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.DayOfWeek;
import java.time.LocalTime;

public record WorkingDay(DayOfWeek day, LocalTime start, LocalTime end) {

    public WorkingDay {
        if (!start.isBefore(end)) {
            throw new InvalidInputException("working hours on " + day + " must start before they end");
        }
    }
}
