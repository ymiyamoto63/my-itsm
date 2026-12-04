package com.example.backend.analytics.report.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

public record ReportPeriod(LocalDate first, LocalDate last) {

    public static final int MAX_DAYS = 92;

    public ReportPeriod {
        if (last.isBefore(first)) {
            throw new InvalidInputException("a report period ends on or after it starts");
        }
        if (ChronoUnit.DAYS.between(first, last) >= MAX_DAYS) {
            throw new InvalidInputException("a report period spans at most " + MAX_DAYS + " days");
        }
    }

    public static ReportPeriod lastDays(int count, LocalDate today) {
        if (count < 1) {
            throw new InvalidInputException("a report period has at least one day");
        }
        return new ReportPeriod(today.minusDays(count - 1L), today);
    }

    public List<LocalDate> days() {
        return first.datesUntil(last.plusDays(1)).toList();
    }

    public Instant start(ZoneId zone) {
        return first.atStartOfDay(zone).toInstant();
    }

    public Instant end(ZoneId zone) {
        return last.plusDays(1).atStartOfDay(zone).toInstant();
    }
}
