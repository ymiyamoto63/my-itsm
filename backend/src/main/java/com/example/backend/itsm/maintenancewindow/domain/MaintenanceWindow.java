package com.example.backend.itsm.maintenancewindow.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.TextStyle;
import java.util.Locale;

public record MaintenanceWindow(DayOfWeek day, LocalTime start, LocalTime end) {

    private static final Duration DAY = Duration.ofDays(1);

    public MaintenanceWindow {
        if (start.equals(end)) {
            throw new InvalidInputException("a maintenance window ends at another time than it starts");
        }
    }

    public Duration length() {
        Duration length = Duration.between(start, end);
        return length.isNegative() ? length.plus(DAY) : length;
    }

    public boolean covers(ZonedDateTime from, ZonedDateTime to) {
        LocalDate first = from.toLocalDate();
        for (LocalDate opening : new LocalDate[] {first.minusDays(1), first}) {
            if (opening.getDayOfWeek() == day) {
                ZonedDateTime opens = opening.atTime(start).atZone(from.getZone());
                ZonedDateTime closes = opens.plus(length());
                if (!from.isBefore(opens) && !to.isAfter(closes)) {
                    return true;
                }
            }
        }
        return false;
    }

    public String text() {
        return day.getDisplayName(TextStyle.SHORT, Locale.JAPANESE) + " " + start + "〜" + end;
    }
}
