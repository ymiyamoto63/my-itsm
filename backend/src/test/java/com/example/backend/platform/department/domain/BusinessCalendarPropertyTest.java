package com.example.backend.platform.department.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.constraints.IntRange;

class BusinessCalendarPropertyTest {

    static final List<ZoneId> ZONES = List.of(
            ZoneId.of("Asia/Tokyo"),
            ZoneId.of("America/New_York"),
            ZoneId.of("Europe/London"),
            ZoneId.of("Australia/Lord_Howe"));
    private static final Instant ORIGIN = Instant.parse("2026-01-01T00:00:00Z");
    private static final int MINUTES_IN_A_YEAR = 366 * 24 * 60;
    private static final int THREE_WEEKS = 21 * 24 * 60;

    @Property(seed = "20261206")
    @Requirement(id = "I7", value = "営業時間は、期間をどこで分けても合計が変わらず、期間の長さを超えず、24 時間営業ではすべての分を数える")
    void workingTimeAddsUpAcrossAnySplit(
            @ForAll("calendars") BusinessCalendar calendar,
            @ForAll @IntRange(max = MINUTES_IN_A_YEAR) int start,
            @ForAll @IntRange(max = THREE_WEEKS) int firstPart,
            @ForAll @IntRange(max = THREE_WEEKS) int secondPart) {
        Instant from = minute(start);
        Instant split = from.plus(Duration.ofMinutes(firstPart));
        Instant to = split.plus(Duration.ofMinutes(secondPart));

        assertThat(calendar.workingTimeBetween(from, split).plus(calendar.workingTimeBetween(split, to)))
                .isEqualTo(calendar.workingTimeBetween(from, to));
    }

    @Property(seed = "20261206")
    @Requirement(id = "I7")
    void workingTimeIsNeverMoreThanTheTimeBetween(
            @ForAll("calendars") BusinessCalendar calendar,
            @ForAll @IntRange(max = MINUTES_IN_A_YEAR) int start,
            @ForAll @IntRange(min = -THREE_WEEKS, max = THREE_WEEKS) int length) {
        Instant from = minute(start);
        Instant to = from.plus(Duration.ofMinutes(length));

        assertThat(calendar.workingTimeBetween(from, to))
                .isBetween(Duration.ZERO, Duration.between(from, to).abs());
    }

    @Property(seed = "20261206")
    @Requirement(id = "I7")
    void aroundTheClockCountsEveryMinute(
            @ForAll("zones") ZoneId zone,
            @ForAll @IntRange(max = MINUTES_IN_A_YEAR) int start,
            @ForAll @IntRange(max = THREE_WEEKS) int length) {
        Instant from = minute(start);
        Instant to = from.plus(Duration.ofMinutes(length));

        assertThat(BusinessCalendar.aroundTheClock(zone).workingTimeBetween(from, to))
                .isEqualTo(Duration.between(from, to));
    }

    @Provide
    Arbitrary<ZoneId> zones() {
        return Arbitraries.of(ZONES);
    }

    @Provide
    Arbitrary<BusinessCalendar> calendars() {
        return calendarsIn(zones());
    }

    static Arbitrary<BusinessCalendar> calendarsIn(Arbitrary<ZoneId> zones) {
        Arbitrary<List<WorkingDay>> days = Arbitraries.subsetOf(DayOfWeek.values())
                .ofMinSize(1)
                .flatMap(chosen -> Combinators.combine(chosen.stream()
                                .map(BusinessCalendarPropertyTest::hours)
                                .toList())
                        .as(List::copyOf));
        Arbitrary<List<Holiday>> holidays =
                Arbitraries.integers().between(0, 365).set().ofMaxSize(20).map(BusinessCalendarPropertyTest::holidays);
        return Combinators.combine(zones, days, holidays).as(BusinessCalendar::new);
    }

    private static Arbitrary<WorkingDay> hours(DayOfWeek day) {
        Arbitrary<Integer> quarters = Arbitraries.integers().between(0, 96);
        return Combinators.combine(quarters, quarters)
                .filter((a, b) -> !a.equals(b))
                .as((a, b) -> new WorkingDay(day, time(Math.min(a, b)), time(Math.max(a, b))));
    }

    private static LocalTime time(int quarter) {
        return quarter == 96 ? LocalTime.MAX : LocalTime.of(quarter / 4, quarter % 4 * 15);
    }

    private static List<Holiday> holidays(Set<Integer> days) {
        return days.stream()
                .map(day -> new Holiday(LocalDate.of(2026, 1, 1).plusDays(day), "休み"))
                .toList();
    }

    private static Instant minute(int minutes) {
        return ORIGIN.plus(Duration.ofMinutes(minutes));
    }
}
