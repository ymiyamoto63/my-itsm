package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.supportdesk.domain.BusinessCalendar;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

record CalendarResponse(String timeZone, List<Day> workingHours, List<HolidayItem> holidays) {

    record Day(DayOfWeek day, LocalTime start, LocalTime end) {}

    record HolidayItem(LocalDate date, String name) {}

    static CalendarResponse of(BusinessCalendar calendar) {
        return new CalendarResponse(
                calendar.zone().getId(),
                calendar.workingDays().stream()
                        .map(day -> new Day(day.day(), day.start(), day.end()))
                        .toList(),
                calendar.holidays().stream()
                        .map(holiday -> new HolidayItem(holiday.date(), holiday.name()))
                        .toList());
    }
}
