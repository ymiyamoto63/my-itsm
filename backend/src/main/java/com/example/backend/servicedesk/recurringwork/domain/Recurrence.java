package com.example.backend.servicedesk.recurringwork.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

public record Recurrence(
        Frequency frequency,
        @Nullable DayOfWeek weekday,
        @Nullable Integer monthDay,
        int intervalMonths,
        LocalTime time,
        LocalDate startsOn,
        @Nullable LocalDate endsOn,
        HolidayPolicy holidays) {

    public static final int MAX_INTERVAL_MONTHS = 12;
    private static final int DAYS_SEARCHED = 3 * 366;
    private static final int DAYS_SHIFTED = 31;

    public Recurrence {
        if ((frequency == Frequency.WEEKLY) != (weekday != null)) {
            throw new InvalidInputException("only a weekly schedule names a day of the week");
        }
        if ((frequency == Frequency.MONTHLY) != (monthDay != null)) {
            throw new InvalidInputException("only a monthly schedule names a day of the month");
        }
        if (monthDay != null && (monthDay < 1 || monthDay > 31)) {
            throw new InvalidInputException("a day of the month is 1 to 31");
        }
        if (frequency == Frequency.MONTHLY
                ? intervalMonths < 1 || intervalMonths > MAX_INTERVAL_MONTHS
                : intervalMonths != 1) {
            throw new InvalidInputException("a monthly schedule repeats every 1 to " + MAX_INTERVAL_MONTHS + " months");
        }
        if (endsOn != null && endsOn.isBefore(startsOn)) {
            throw new InvalidInputException("a schedule ends on or after the day it starts");
        }
        time = time.truncatedTo(ChronoUnit.MINUTES);
    }

    public Optional<Occurrence> nextAfter(LocalDateTime after, Predicate<LocalDate> workingDay) {
        LocalDate from = after.toLocalDate().isAfter(startsOn) ? after.toLocalDate() : startsOn;
        for (int offset = 0; offset < DAYS_SEARCHED; offset++) {
            LocalDate date = from.plusDays(offset);
            if (endsOn != null && date.isAfter(endsOn)) {
                return Optional.empty();
            }
            if (falls(date)) {
                Optional<LocalDate> shifted = shifted(date, workingDay);
                if (shifted.isPresent() && shifted.get().atTime(time).isAfter(after)) {
                    return Optional.of(new Occurrence(date, shifted.get().atTime(time)));
                }
            }
        }
        return Optional.empty();
    }

    public String describe() {
        String when = switch (frequency) {
            case DAILY -> "毎日";
            case WEEKLY -> "毎週 " + weekday;
            case MONTHLY -> (intervalMonths == 1 ? "毎月" : intervalMonths + " か月ごと") + " " + monthDay + " 日";
        };
        return when + " " + time + " " + holidays + " " + startsOn + "〜" + (endsOn == null ? "" : endsOn);
    }

    private boolean falls(LocalDate date) {
        return switch (frequency) {
            case DAILY -> true;
            case WEEKLY -> date.getDayOfWeek() == weekday;
            case MONTHLY -> {
                YearMonth month = YearMonth.from(date);
                long months = ChronoUnit.MONTHS.between(YearMonth.from(startsOn), month);
                int day = Math.min(monthDay == null ? 1 : monthDay, month.lengthOfMonth());
                yield months % intervalMonths == 0 && date.getDayOfMonth() == day;
            }
        };
    }

    private Optional<LocalDate> shifted(LocalDate date, Predicate<LocalDate> workingDay) {
        if (holidays == HolidayPolicy.KEEP || workingDay.test(date)) {
            return Optional.of(date);
        }
        int step = switch (holidays) {
            case BEFORE -> -1;
            case AFTER -> 1;
            case KEEP, SKIP -> 0;
        };
        if (step == 0) {
            return Optional.empty();
        }
        for (int days = 1; days <= DAYS_SHIFTED; days++) {
            LocalDate candidate = date.plusDays((long) step * days);
            if (workingDay.test(candidate)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }
}
