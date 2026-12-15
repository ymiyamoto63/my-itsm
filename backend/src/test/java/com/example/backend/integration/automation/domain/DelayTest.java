package com.example.backend.integration.automation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.department.domain.Holiday;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

class DelayTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    private static final BusinessCalendar WEEKDAYS = BusinessCalendar.standard();

    @Test
    void plainTimeCountsEveryMinute() {
        Delay hour = new Delay.Elapsed(Duration.ofHours(1));
        Instant saturday = at(2026, 12, 12, 10, 0);

        assertThat(hour.isOver(saturday, saturday.plus(Duration.ofMinutes(59)), WEEKDAYS))
                .isFalse();
        assertThat(hour.isOver(saturday, saturday.plus(Duration.ofHours(1)), WEEKDAYS))
                .isTrue();
        assertThat(hour.atLeast()).isEqualTo(Duration.ofHours(1));
    }

    @Test
    @Requirement(id = "R69-0-236")
    void workingTimeCountsOnlyTheOpeningHoursOfTheCalendar() {
        Delay twoHours = new Delay.WorkingTime(Duration.ofHours(2));
        Instant fridayAt5 = at(2026, 12, 11, 17, 0);

        assertThat(twoHours.isOver(fridayAt5, at(2026, 12, 14, 9, 59), WEEKDAYS))
                .isFalse();
        assertThat(twoHours.isOver(fridayAt5, at(2026, 12, 14, 10, 0), WEEKDAYS))
                .isTrue();
        assertThat(twoHours.atLeast()).isEqualTo(Duration.ofHours(2));
    }

    @Test
    @Requirement(id = "R69-0-236")
    void businessDaysEndAtTheOpeningOfTheLastWorkingDay() {
        Delay fiveDays = new Delay.BusinessDays(5);
        Instant fridayNight = at(2026, 12, 11, 23, 0);
        BusinessCalendar withHoliday = new BusinessCalendar(
                TOKYO, WEEKDAYS.workingDays(), List.of(new Holiday(LocalDate.of(2026, 12, 16), "休み")));

        assertThat(fiveDays.isOver(fridayNight, at(2026, 12, 18, 8, 59), WEEKDAYS))
                .isFalse();
        assertThat(fiveDays.isOver(fridayNight, at(2026, 12, 18, 9, 0), WEEKDAYS))
                .isTrue();
        assertThat(fiveDays.isOver(fridayNight, at(2026, 12, 18, 9, 0), withHoliday))
                .isFalse();
        assertThat(fiveDays.isOver(fridayNight, at(2026, 12, 21, 9, 0), withHoliday))
                .isTrue();
        assertThat(new Delay.BusinessDays(1).isOver(at(2026, 12, 14, 23, 0), at(2026, 12, 15, 9, 0), WEEKDAYS))
                .isTrue();
        assertThat(new Delay.BusinessDays(1).atLeast()).isEqualTo(Duration.ZERO);
        assertThat(fiveDays.atLeast()).isEqualTo(Duration.ofDays(4));
    }

    @Test
    @Requirement(id = "R69-0-234")
    void delaysAreAMinuteToThirtyDaysOrOneToThirtyBusinessDays() {
        assertThat(new Delay.Elapsed(Duration.ofMinutes(1)).duration()).isEqualTo(Duration.ofMinutes(1));
        assertThat(new Delay.WorkingTime(Duration.ofDays(30)).duration()).isEqualTo(Duration.ofDays(30));
        assertThat(new Delay.BusinessDays(30).days()).isEqualTo(30);
        assertThat(new Delay.BusinessDays(1).days()).isEqualTo(1);
        assertThatThrownBy(() -> new Delay.Elapsed(Duration.ofSeconds(59))).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new Delay.WorkingTime(Duration.ofDays(30).plusMinutes(1)))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new Delay.BusinessDays(0)).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new Delay.BusinessDays(31)).isInstanceOf(InvalidInputException.class);
    }

    @Test
    void delaysAreStoredAsAnAmountInAUnit() {
        for (Delay delay : List.of(
                new Delay.Elapsed(Duration.ofMinutes(90)),
                new Delay.WorkingTime(Duration.ofHours(40)),
                new Delay.BusinessDays(5))) {
            assertThat(Delay.of(delay.unit(), delay.amount())).isEqualTo(delay);
        }
        assertThat(new Delay.Elapsed(Duration.ofMinutes(90)).amount()).isEqualTo(90);
        assertThat(new Delay.WorkingTime(Duration.ofHours(40)).unit()).isEqualTo(Delay.Unit.WORKING_MINUTES);
        assertThat(new Delay.BusinessDays(5).amount()).isEqualTo(5);
    }

    private static Instant at(int year, int month, int day, int hour, int minute) {
        return LocalDateTime.of(year, month, day, hour, minute).atZone(TOKYO).toInstant();
    }
}
