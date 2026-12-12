package com.example.backend.platform.department.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

public record BusinessCalendar(ZoneId zone, List<WorkingDay> workingDays, List<Holiday> holidays) {

    public static final int MAX_HOLIDAYS = 400;
    private static final int YEARS_SEARCHED = 10;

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

    public static BusinessCalendar aroundTheClock(ZoneId zone) {
        return new BusinessCalendar(
                zone,
                Arrays.stream(DayOfWeek.values())
                        .map(day -> new WorkingDay(day, LocalTime.MIN, LocalTime.MAX))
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

    public Duration workingTimeBetween(Instant from, Instant to) {
        LocalDate first = from.atZone(zone).toLocalDate();
        LocalDate last = to.atZone(zone).toLocalDate();
        if (last.isBefore(first)) {
            return Duration.ZERO;
        }
        return first.datesUntil(last.plusDays(1))
                .map(date -> workingTimeOn(date, from, to))
                .reduce(Duration.ZERO, Duration::plus);
    }

    public Instant openingOfWorkingDayAfter(Instant from, int days) {
        if (days < 1) {
            throw new InvalidInputException("count at least one working day");
        }
        LocalDate date = from.atZone(zone).toLocalDate();
        LocalDate giveUpAt = date.plusYears(YEARS_SEARCHED);
        int counted = 0;
        while (date.isBefore(giveUpAt)) {
            date = date.plusDays(1);
            Optional<WorkingDay> working = workingDayOn(date);
            if (working.isPresent() && ++counted == days) {
                return date.atTime(working.get().start()).atZone(zone).toInstant();
            }
        }
        throw new IllegalStateException("no working day within " + YEARS_SEARCHED + " years");
    }

    public boolean isWorkingDay(LocalDate date) {
        return workingDayOn(date).isPresent();
    }

    private Optional<WorkingDay> workingDayOn(LocalDate date) {
        if (holidays.stream().anyMatch(holiday -> holiday.date().equals(date))) {
            return Optional.empty();
        }
        return workingDays.stream()
                .filter(day -> day.day() == date.getDayOfWeek())
                .findFirst();
    }

    private Duration workingTimeOn(LocalDate date, Instant from, Instant to) {
        return workingDayOn(date)
                .map(day ->
                        overlap(date.atTime(day.start()).atZone(zone).toInstant(), day.closesAt(date, zone), from, to))
                .orElse(Duration.ZERO);
    }

    private static Duration overlap(Instant open, Instant close, Instant from, Instant to) {
        Instant start = open.isAfter(from) ? open : from;
        Instant end = close.isBefore(to) ? close : to;
        return start.isBefore(end) ? Duration.between(start, end) : Duration.ZERO;
    }

    private static <T, K extends Comparable<K>> List<T> sortedUnique(List<T> items, Function<T, K> key, String what) {
        if (items.stream().map(key).distinct().count() != items.size()) {
            throw new InvalidInputException("a " + what + " appears twice");
        }
        return items.stream().sorted(Comparator.comparing(key)).toList();
    }
}
