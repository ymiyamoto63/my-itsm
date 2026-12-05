package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.supportdesk.domain.BusinessCalendar;
import com.example.backend.platform.supportdesk.domain.Holiday;
import com.example.backend.platform.supportdesk.domain.WorkingDay;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

record CalendarRequest(
        @NotNull String timeZone,
        @NotNull List<@NotNull @Valid Day> workingHours,
        @NotNull List<@NotNull @Valid HolidayItem> holidays) {

    record Day(
            @NotNull DayOfWeek day,
            @NotNull LocalTime start,
            @NotNull LocalTime end) {}

    record HolidayItem(@NotNull LocalDate date, @NotNull String name) {}

    BusinessCalendar toCalendar() {
        return new BusinessCalendar(
                BusinessCalendar.zoneNamed(timeZone),
                workingHours.stream()
                        .map(day -> new WorkingDay(day.day(), day.start(), day.end()))
                        .toList(),
                holidays.stream()
                        .map(holiday -> new Holiday(holiday.date(), holiday.name()))
                        .toList());
    }
}
