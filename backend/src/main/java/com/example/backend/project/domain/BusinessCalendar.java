package com.example.backend.project.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

public record BusinessCalendar(ZoneId zone, List<WorkingDay> workingDays, List<Holiday> holidays) {

    public static final int MAX_HOLIDAYS = 400;

    public static BusinessCalendar standard() {
        return new BusinessCalendar(
                ZoneId.of("Asia/Tokyo"),
                Stream.of(
                                DayOfWeek.MONDAY,
                                DayOfWeek.TUESDAY,
                                DayOfWeek.WEDNESDAY,
                                DayOfWeek.THURSDAY,
                                DayOfWeek.FRIDAY)
                        .map(day -> new WorkingDay(day, LocalTime.of(9, 0), LocalTime.of(18, 0)))
                        .toList(),
                List.of());
    }

    public BusinessCalendar {
        workingDays = sortedUnique(workingDays, WorkingDay::day, "working day");
        holidays = sortedUnique(holidays, Holiday::date, "holiday");
        if (workingDays.isEmpty()) {
            throw new InvalidInputException("a calendar needs at least one working day");
        }
        if (holidays.size() > MAX_HOLIDAYS) {
            throw new InvalidInputException("a calendar has at most " + MAX_HOLIDAYS + " holidays");
        }
    }

    public static ZoneId zoneNamed(String name) {
        if (!ZoneId.getAvailableZoneIds().contains(name)) {
            throw new InvalidInputException("unknown time zone " + name);
        }
        return ZoneId.of(name);
    }

    private static <T, K extends Comparable<K>> List<T> sortedUnique(List<T> items, Function<T, K> key, String what) {
        if (items.stream().map(key).distinct().count() != items.size()) {
            throw new InvalidInputException("a " + what + " appears twice");
        }
        return items.stream().sorted(Comparator.comparing(key)).toList();
    }
}
