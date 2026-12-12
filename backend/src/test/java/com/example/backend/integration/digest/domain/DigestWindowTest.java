package com.example.backend.integration.digest.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class DigestWindowTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 14);

    @Test
    void theWindowOpensAtTheTimeForAnHourOnWorkingDays() {
        LocalTime at = LocalTime.of(8, 30);
        assertThat(DigestWindow.isOpen(at, MONDAY.atTime(8, 29, 59), DigestWindowTest::isWeekday))
                .isFalse();
        assertThat(DigestWindow.isOpen(at, MONDAY.atTime(8, 30), DigestWindowTest::isWeekday))
                .isTrue();
        assertThat(DigestWindow.isOpen(at, MONDAY.atTime(9, 29, 59), DigestWindowTest::isWeekday))
                .isTrue();
        assertThat(DigestWindow.isOpen(at, MONDAY.atTime(9, 30), DigestWindowTest::isWeekday))
                .isFalse();
        assertThat(DigestWindow.isOpen(at, MONDAY.minusDays(1).atTime(8, 40), DigestWindowTest::isWeekday))
                .isFalse();
    }

    @Test
    void aLateTimeDoesNotSpillIntoTheNextDay() {
        LocalTime at = LocalTime.of(23, 30);
        LocalDateTime justAfterMidnight = MONDAY.plusDays(1).atTime(0, 10);
        assertThat(DigestWindow.isOpen(at, MONDAY.atTime(23, 59), DigestWindowTest::isWeekday))
                .isTrue();
        assertThat(DigestWindow.isOpen(at, justAfterMidnight, DigestWindowTest::isWeekday))
                .isFalse();
    }

    private static boolean isWeekday(LocalDate day) {
        return day.getDayOfWeek() != DayOfWeek.SATURDAY && day.getDayOfWeek() != DayOfWeek.SUNDAY;
    }
}
