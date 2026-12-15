package com.example.backend.servicedesk.recurringwork.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class RecurrenceTest {

    private static final LocalTime NINE = LocalTime.of(9, 0);
    private static final LocalDate START = LocalDate.of(2026, 1, 1);

    @Test
    @Requirement(id = "R69-0-59")
    void aDailyScheduleRunsTheSameDayWhenTheTimeIsStillAhead() {
        Recurrence daily = recurrence(Frequency.DAILY, null, null, 1, HolidayPolicy.KEEP, null);
        assertThat(next(daily, LocalDateTime.of(2026, 1, 10, 8, 59))).contains(at(2026, 1, 10, 10));
        assertThat(next(daily, LocalDateTime.of(2026, 1, 10, 9, 0))).contains(at(2026, 1, 11, 11));
        assertThat(next(daily, LocalDateTime.of(2025, 12, 1, 0, 0))).contains(at(2026, 1, 1, 1));
    }

    @Test
    @Requirement(id = "R69-0-59")
    void aWeeklyScheduleRunsOnItsDay() {
        Recurrence weekly = recurrence(Frequency.WEEKLY, DayOfWeek.MONDAY, null, 1, HolidayPolicy.KEEP, null);
        assertThat(next(weekly, LocalDateTime.of(2026, 1, 6, 0, 0))).contains(at(2026, 1, 12, 12));
    }

    @Test
    @Requirement(id = "R69-0-59", value = "定期作業は毎日・毎週の決めた曜日・毎月の決めた日 (1〜12 か月ごと) に繰り返し、その月に無い日は月の最終日に作る")
    void aMonthlyScheduleOnTheThirtyFirstRunsOnTheLastDayOfShortMonths() {
        Recurrence monthly = recurrence(Frequency.MONTHLY, null, 31, 1, HolidayPolicy.KEEP, null);
        assertThat(next(monthly, LocalDateTime.of(2026, 2, 1, 0, 0))).contains(at(2026, 2, 28, 28));
        Recurrence quarterly = recurrence(Frequency.MONTHLY, null, 1, 3, HolidayPolicy.KEEP, null);
        assertThat(next(quarterly, LocalDateTime.of(2026, 1, 1, 10, 0))).contains(at(2026, 4, 1, 1));
    }

    @Test
    @Requirement(id = "R69-0-60", value = "定期作業の休日に当たる回は、そのまま作る・飛ばす・前か後の営業日に移すから選べ、移すのは 31 日まで")
    void aHolidayIsKeptSkippedOrMovedToTheNearestWorkingDay() {
        LocalDateTime friday = LocalDateTime.of(2026, 1, 9, 10, 0);
        assertThat(next(recurrence(Frequency.DAILY, null, null, 1, HolidayPolicy.KEEP, null), friday))
                .contains(at(2026, 1, 10, 10));
        assertThat(next(recurrence(Frequency.DAILY, null, null, 1, HolidayPolicy.SKIP, null), friday))
                .contains(at(2026, 1, 12, 12));
        Recurrence saturday = recurrence(Frequency.WEEKLY, DayOfWeek.SATURDAY, null, 1, HolidayPolicy.BEFORE, null);
        assertThat(next(saturday, LocalDateTime.of(2026, 1, 9, 8, 0)))
                .contains(new Occurrence(LocalDate.of(2026, 1, 10), LocalDateTime.of(2026, 1, 9, 9, 0)));
        Recurrence after = recurrence(Frequency.WEEKLY, DayOfWeek.SATURDAY, null, 1, HolidayPolicy.AFTER, null);
        assertThat(next(after, friday))
                .contains(new Occurrence(LocalDate.of(2026, 1, 10), LocalDateTime.of(2026, 1, 12, 9, 0)));
        assertThat(next(after, friday, date -> false)).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-60")
    void aHolidayMovesAtMostThirtyOneDays() {
        LocalDate saturday = LocalDate.of(2026, 1, 3);
        Recurrence once = recurrence(Frequency.WEEKLY, DayOfWeek.SATURDAY, null, 1, HolidayPolicy.AFTER, saturday);
        LocalDateTime before = LocalDateTime.of(2026, 1, 1, 0, 0);
        assertThat(next(once, before, date -> date.equals(saturday.plusDays(31))))
                .contains(new Occurrence(saturday, saturday.plusDays(31).atTime(NINE)));
        assertThat(next(once, before, date -> date.equals(saturday.plusDays(32))))
                .isEmpty();
    }

    @Test
    void theSearchForTheNextRunCoversThreeYears() {
        Recurrence daily = recurrence(Frequency.DAILY, null, null, 1, HolidayPolicy.SKIP, null);
        LocalDateTime before = LocalDateTime.of(2025, 12, 31, 0, 0);
        assertThat(next(daily, before, date -> date.equals(START.plusDays(3 * 366 - 1))))
                .isPresent();
        assertThat(next(daily, before, date -> date.equals(START.plusDays(3 * 366))))
                .isEmpty();
    }

    @Test
    void aScheduleDescribesItself() {
        assertThat(recurrence(Frequency.DAILY, null, null, 1, HolidayPolicy.KEEP, null)
                        .describe())
                .isEqualTo("毎日 09:00 KEEP 2026-01-01〜");
        assertThat(recurrence(Frequency.WEEKLY, DayOfWeek.MONDAY, null, 1, HolidayPolicy.SKIP, START.plusDays(9))
                        .describe())
                .isEqualTo("毎週 MONDAY 09:00 SKIP 2026-01-01〜2026-01-10");
        assertThat(recurrence(Frequency.MONTHLY, null, 5, 1, HolidayPolicy.AFTER, null)
                        .describe())
                .isEqualTo("毎月 5 日 09:00 AFTER 2026-01-01〜");
        assertThat(recurrence(Frequency.MONTHLY, null, 5, 3, HolidayPolicy.BEFORE, null)
                        .describe())
                .isEqualTo("3 か月ごと 5 日 09:00 BEFORE 2026-01-01〜");
    }

    @Test
    @Requirement(id = "R69-0-61", value = "終わりの日を過ぎた定期作業は依頼を作らない")
    void aScheduleStopsAfterItsLastDay() {
        Recurrence daily = recurrence(Frequency.DAILY, null, null, 1, HolidayPolicy.KEEP, LocalDate.of(2026, 1, 3));
        assertThat(next(daily, LocalDateTime.of(2026, 1, 3, 8, 0))).contains(at(2026, 1, 3, 3));
        assertThat(next(daily, LocalDateTime.of(2026, 1, 3, 9, 0))).isEmpty();
    }

    @Test
    void aScheduleNamesOnlyTheDaysItsFrequencyUses() {
        assertThatThrownBy(() -> recurrence(Frequency.WEEKLY, null, null, 1, HolidayPolicy.KEEP, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> recurrence(Frequency.DAILY, DayOfWeek.MONDAY, null, 1, HolidayPolicy.KEEP, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> recurrence(Frequency.MONTHLY, null, null, 1, HolidayPolicy.KEEP, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> recurrence(Frequency.DAILY, null, 1, 1, HolidayPolicy.KEEP, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> recurrence(Frequency.MONTHLY, null, 0, 1, HolidayPolicy.KEEP, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> recurrence(Frequency.MONTHLY, null, 32, 1, HolidayPolicy.KEEP, null))
                .isInstanceOf(InvalidInputException.class);
        assertThat(recurrence(Frequency.MONTHLY, null, 31, 12, HolidayPolicy.KEEP, null)
                        .monthDay())
                .isEqualTo(31);
        assertThatThrownBy(() -> recurrence(Frequency.MONTHLY, null, 1, 0, HolidayPolicy.KEEP, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> recurrence(Frequency.MONTHLY, null, 1, 13, HolidayPolicy.KEEP, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> recurrence(Frequency.DAILY, null, null, 2, HolidayPolicy.KEEP, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> recurrence(Frequency.DAILY, null, null, 1, HolidayPolicy.KEEP, START.minusDays(1)))
                .isInstanceOf(InvalidInputException.class);
        assertThat(recurrence(Frequency.DAILY, null, null, 1, HolidayPolicy.KEEP, START)
                        .endsOn())
                .isEqualTo(START);
    }

    @Test
    @Requirement(id = "R69-0-62", value = "定期作業の件名の {年月} と {日付} は、作る回の年月と日付に置き換わる")
    void theSummaryNamesTheDayTheWorkIsFor() {
        RecurringWork work = work(" {年月} の点検 {日付} ", "");
        assertThat(work.summaryFor(LocalDate.of(2026, 3, 9))).isEqualTo("2026年3月 の点検 2026年3月9日");
        assertThat(work("x".repeat(250) + "{日付}", "").summaryFor(LocalDate.of(2026, 3, 9)))
                .hasSize(255);
    }

    @Test
    @Requirement(id = "R69-0-63", value = "定期作業の件名は 1〜255 文字、説明は 10,000 文字まで")
    void aWorkKeepsItsTextWithinTheLimits() {
        assertThat(work("x".repeat(255), "y".repeat(10000)).summary()).hasSize(255);
        assertThatThrownBy(() -> work("x".repeat(256), "")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> work("  ", "")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> work("点検", "y".repeat(10001))).isInstanceOf(InvalidInputException.class);
    }

    private static RecurringWork work(String summary, String details) {
        return new RecurringWork(
                new RecurringWorkId(UUID.randomUUID()),
                new RequestTypeId(UUID.randomUUID()),
                summary,
                details,
                new UserId(UUID.randomUUID()),
                Priority.MEDIUM,
                recurrence(Frequency.DAILY, null, null, 1, HolidayPolicy.KEEP, null),
                true);
    }

    private static Recurrence recurrence(
            Frequency frequency,
            @Nullable DayOfWeek weekday,
            @Nullable Integer monthDay,
            int interval,
            HolidayPolicy holidays,
            @Nullable LocalDate endsOn) {
        return new Recurrence(frequency, weekday, monthDay, interval, NINE, START, endsOn, holidays);
    }

    private static Optional<Occurrence> next(Recurrence recurrence, LocalDateTime after) {
        return next(recurrence, after, RecurrenceTest::isWeekday);
    }

    private static Optional<Occurrence> next(
            Recurrence recurrence, LocalDateTime after, Predicate<LocalDate> workingDay) {
        return recurrence.nextAfter(after, workingDay);
    }

    private static boolean isWeekday(LocalDate date) {
        return date.getDayOfWeek() != DayOfWeek.SATURDAY && date.getDayOfWeek() != DayOfWeek.SUNDAY;
    }

    private static Occurrence at(int year, int month, int day, int runDay) {
        return new Occurrence(LocalDate.of(year, month, day), LocalDateTime.of(year, month, runDay, 9, 0));
    }
}
