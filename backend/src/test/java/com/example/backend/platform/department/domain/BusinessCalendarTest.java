package com.example.backend.platform.department.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class BusinessCalendarTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    private static final WorkingDay MONDAY = day(DayOfWeek.MONDAY, 9, 18);
    private static final WorkingDay FRIDAY = day(DayOfWeek.FRIDAY, 10, 17);

    @Test
    @Requirement(id = "R69-0-146")
    void standardIsWeekdaysNineToSixInTokyo() {
        assertThat(BusinessCalendar.standard().zone()).isEqualTo(TOKYO);
        assertThat(BusinessCalendar.standard().workingDays())
                .extracting(WorkingDay::day)
                .containsExactly(
                        DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY);
        assertThat(BusinessCalendar.standard().workingDays())
                .allMatch(day ->
                        day.start().equals(LocalTime.of(9, 0)) && day.end().equals(LocalTime.of(18, 0)));
        assertThat(BusinessCalendar.standard().holidays()).isEmpty();
    }

    @Test
    void sortsDaysAndHolidays() {
        Holiday newYear = new Holiday(LocalDate.of(2027, 1, 1), "元日");
        Holiday christmas = new Holiday(LocalDate.of(2026, 12, 25), "クリスマス");

        BusinessCalendar calendar = new BusinessCalendar(TOKYO, List.of(FRIDAY, MONDAY), List.of(newYear, christmas));

        assertThat(calendar.workingDays()).containsExactly(MONDAY, FRIDAY);
        assertThat(calendar.holidays()).containsExactly(christmas, newYear);
    }

    @Test
    @Requirement(id = "R69-0-147")
    void needsAWorkingDay() {
        assertThatThrownBy(() -> new BusinessCalendar(TOKYO, List.of(), List.of()))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-147")
    void dayAndHolidayAppearOnce() {
        Holiday holiday = new Holiday(LocalDate.of(2026, 12, 25), "休み");

        assertThatThrownBy(() -> new BusinessCalendar(TOKYO, List.of(MONDAY, day(DayOfWeek.MONDAY, 13, 15)), List.of()))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new BusinessCalendar(
                        TOKYO, List.of(MONDAY), List.of(holiday, new Holiday(holiday.date(), "別名"))))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-147")
    void holdsUpToFourHundredHolidays() {
        assertThat(new BusinessCalendar(TOKYO, List.of(MONDAY), holidays(BusinessCalendar.MAX_HOLIDAYS)).holidays())
                .hasSize(BusinessCalendar.MAX_HOLIDAYS);
        assertThatThrownBy(
                        () -> new BusinessCalendar(TOKYO, List.of(MONDAY), holidays(BusinessCalendar.MAX_HOLIDAYS + 1)))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-147")
    void workingHoursStartBeforeTheyEnd() {
        assertThat(new WorkingDay(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(9, 1)).end())
                .isEqualTo(LocalTime.of(9, 1));
        assertThatThrownBy(() -> day(DayOfWeek.MONDAY, 9, 9)).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> day(DayOfWeek.MONDAY, 18, 9)).isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-147")
    void holidayNeedsAName() {
        assertThat(new Holiday(LocalDate.of(2026, 12, 25), " 休み ").name()).isEqualTo("休み");
        assertThatThrownBy(() -> new Holiday(LocalDate.of(2026, 12, 25), " "))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-147")
    void acceptsOnlyNamedTimeZones() {
        assertThat(BusinessCalendar.zoneNamed("Europe/London")).isEqualTo(ZoneId.of("Europe/London"));
        assertThatThrownBy(() -> BusinessCalendar.zoneNamed("+09:00")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> BusinessCalendar.zoneNamed("Mars/Olympus")).isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-149", value = "2 つの時刻の間の営業時間は、主管部のタイムゾーンで営業時間に入る分だけを数え、営業時間の無い曜日と休日を数えない")
    void countsOnlyTheWorkingHoursBetweenTwoInstants() {
        BusinessCalendar calendar = BusinessCalendar.standard();

        assertThat(calendar.workingTimeBetween(tokyo(2026, 12, 1, 10, 0), tokyo(2026, 12, 1, 11, 30)))
                .isEqualTo(Duration.ofMinutes(90));
        assertThat(calendar.workingTimeBetween(tokyo(2026, 12, 1, 7, 0), tokyo(2026, 12, 1, 20, 0)))
                .isEqualTo(Duration.ofHours(9));
        assertThat(calendar.workingTimeBetween(tokyo(2026, 12, 1, 17, 0), tokyo(2026, 12, 2, 10, 0)))
                .isEqualTo(Duration.ofHours(2));
        assertThat(calendar.workingTimeBetween(tokyo(2026, 12, 1, 18, 0), tokyo(2026, 12, 2, 9, 0)))
                .isEqualTo(Duration.ZERO);
    }

    @Test
    @Requirement(id = "R69-0-149")
    void skipsClosedDaysAndHolidays() {
        Holiday monday = new Holiday(LocalDate.of(2026, 12, 7), "休み");
        BusinessCalendar calendar =
                new BusinessCalendar(TOKYO, BusinessCalendar.standard().workingDays(), List.of(monday));

        assertThat(calendar.workingTimeBetween(tokyo(2026, 12, 4, 17, 0), tokyo(2026, 12, 8, 10, 0)))
                .isEqualTo(Duration.ofHours(2));
        assertThat(calendar.isWorkingDay(LocalDate.of(2026, 12, 4))).isTrue();
        assertThat(calendar.isWorkingDay(LocalDate.of(2026, 12, 5))).isFalse();
        assertThat(calendar.isWorkingDay(LocalDate.of(2026, 12, 7))).isFalse();
    }

    @Test
    @Requirement(id = "R69-0-149")
    void nothingPassesWhenTheEndIsNotAfterTheStart() {
        BusinessCalendar calendar = BusinessCalendar.standard();

        assertThat(calendar.workingTimeBetween(tokyo(2026, 12, 1, 12, 0), tokyo(2026, 12, 1, 12, 0)))
                .isEqualTo(Duration.ZERO);
        assertThat(calendar.workingTimeBetween(tokyo(2026, 12, 2, 12, 0), tokyo(2026, 12, 1, 12, 0)))
                .isEqualTo(Duration.ZERO);
    }

    @Test
    @Requirement(id = "R69-0-149")
    void readsWorkingHoursInTheCalendarsZone() {
        BusinessCalendar london = new BusinessCalendar(
                ZoneId.of("Europe/London"), BusinessCalendar.standard().workingDays(), List.of());

        assertThat(london.workingTimeBetween(tokyo(2026, 12, 1, 9, 0), tokyo(2026, 12, 1, 19, 0)))
                .isEqualTo(Duration.ofHours(1));
    }

    @Test
    void aroundTheClockCountsEveryMinuteOfEveryDay() {
        BusinessCalendar always = BusinessCalendar.aroundTheClock(TOKYO);

        assertThat(always.zone()).isEqualTo(TOKYO);
        assertThat(always.workingTimeBetween(tokyo(2026, 12, 5, 22, 30), tokyo(2026, 12, 7, 1, 15)))
                .isEqualTo(Duration.ofHours(26).plusMinutes(45));
        assertThat(always.workingTimeBetween(tokyo(2026, 12, 5, 0, 0), tokyo(2026, 12, 6, 0, 0)))
                .isEqualTo(Duration.ofHours(24));
    }

    @Test
    @Requirement(id = "R69-0-150", value = "何営業日か後は、営業時間の無い曜日と休日を飛ばして数えた営業日の始業の時刻になる")
    void theWorkingDayAfterSkipsDaysOffAndHolidaysAndOpensOnTime() {
        BusinessCalendar calendar = new BusinessCalendar(
                TOKYO, List.of(MONDAY, FRIDAY), List.of(new Holiday(LocalDate.of(2026, 12, 14), "休み")));

        assertThat(calendar.openingOfWorkingDayAfter(tokyo(2026, 12, 11, 12, 0), 1))
                .isEqualTo(tokyo(2026, 12, 18, 10, 0));
        assertThat(calendar.openingOfWorkingDayAfter(tokyo(2026, 12, 10, 23, 0), 2))
                .isEqualTo(tokyo(2026, 12, 18, 10, 0));
        assertThat(calendar.openingOfWorkingDayAfter(tokyo(2026, 12, 18, 0, 0), 1))
                .isEqualTo(tokyo(2026, 12, 21, 9, 0));
        assertThatThrownBy(() -> calendar.openingOfWorkingDayAfter(tokyo(2026, 12, 18, 0, 0), 0))
                .isInstanceOf(InvalidInputException.class);
    }

    private static Instant tokyo(int year, int month, int day, int hour, int minute) {
        return LocalDateTime.of(year, month, day, hour, minute).atZone(TOKYO).toInstant();
    }

    private static WorkingDay day(DayOfWeek day, int startHour, int endHour) {
        return new WorkingDay(day, LocalTime.of(startHour, 0), LocalTime.of(endHour, 0));
    }

    private static List<Holiday> holidays(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> new Holiday(LocalDate.of(2026, 1, 1).plusDays(i), "休日"))
                .toList();
    }
}
