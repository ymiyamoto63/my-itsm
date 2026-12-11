package com.example.backend.integration.automation.domain;

import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Duration;
import java.time.Instant;

public sealed interface Delay {

    Duration LONGEST = Duration.ofDays(30);
    int MOST_BUSINESS_DAYS = 30;

    enum Unit {
        MINUTES,
        WORKING_MINUTES,
        BUSINESS_DAYS
    }

    static Delay of(Unit unit, int amount) {
        return switch (unit) {
            case MINUTES -> new Elapsed(Duration.ofMinutes(amount));
            case WORKING_MINUTES -> new WorkingTime(Duration.ofMinutes(amount));
            case BUSINESS_DAYS -> new BusinessDays(amount);
        };
    }

    Unit unit();

    int amount();

    boolean isOver(Instant since, Instant now, BusinessCalendar calendar);

    Duration atLeast();

    record Elapsed(Duration duration) implements Delay {

        public Elapsed {
            requireMinutes(duration);
        }

        @Override
        public Unit unit() {
            return Unit.MINUTES;
        }

        @Override
        public int amount() {
            return Math.toIntExact(duration.toMinutes());
        }

        @Override
        public boolean isOver(Instant since, Instant now, BusinessCalendar calendar) {
            return !since.plus(duration).isAfter(now);
        }

        @Override
        public Duration atLeast() {
            return duration;
        }
    }

    record WorkingTime(Duration duration) implements Delay {

        public WorkingTime {
            requireMinutes(duration);
        }

        @Override
        public Unit unit() {
            return Unit.WORKING_MINUTES;
        }

        @Override
        public int amount() {
            return Math.toIntExact(duration.toMinutes());
        }

        @Override
        public boolean isOver(Instant since, Instant now, BusinessCalendar calendar) {
            return calendar.workingTimeBetween(since, now).compareTo(duration) >= 0;
        }

        @Override
        public Duration atLeast() {
            return duration;
        }
    }

    record BusinessDays(int days) implements Delay {

        public BusinessDays {
            if (days < 1 || days > MOST_BUSINESS_DAYS) {
                throw new InvalidInputException("a rule waits from 1 to " + MOST_BUSINESS_DAYS + " business days");
            }
        }

        @Override
        public Unit unit() {
            return Unit.BUSINESS_DAYS;
        }

        @Override
        public int amount() {
            return days;
        }

        @Override
        public boolean isOver(Instant since, Instant now, BusinessCalendar calendar) {
            return !calendar.openingOfWorkingDayAfter(since, days).isAfter(now);
        }

        @Override
        public Duration atLeast() {
            return Duration.ofDays(days - 1L);
        }
    }

    private static void requireMinutes(Duration duration) {
        if (duration.toMinutes() < 1 || duration.compareTo(LONGEST) > 0) {
            throw new InvalidInputException("a rule waits from 1 minute to 30 days");
        }
    }
}
