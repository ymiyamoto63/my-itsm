package com.example.backend.integration.digest.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class DigestWindowTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 14);

    @Test
    @Requirement(id = "R69-0-241", value = "毎朝のまとめは営業日の決めた時刻から 1 時間の間だけ送り、その間を過ぎた分は送らず、次の日にまたがない")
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
    @Requirement(id = "R69-0-241")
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
