package com.example.backend.platform.supportdesk.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

public record WorkingDay(DayOfWeek day, LocalTime start, LocalTime end) {

    public WorkingDay {
        if (!start.isBefore(end)) {
            throw new InvalidInputException("working hours on " + day + " must start before they end");
        }
    }

    public Instant closesAt(LocalDate date, ZoneId zone) {
        return end.equals(LocalTime.MAX)
                ? date.plusDays(1).atStartOfDay(zone).toInstant()
                : date.atTime(end).atZone(zone).toInstant();
    }
}
