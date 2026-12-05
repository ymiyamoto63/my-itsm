package com.example.backend.platform.department.infrastructure;

import com.example.backend.platform.department.application.DepartmentCalendars;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.department.domain.Holiday;
import com.example.backend.platform.department.domain.WorkingDay;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcDepartmentCalendars implements DepartmentCalendars {

    private final JdbcClient jdbc;

    JdbcDepartmentCalendars(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public BusinessCalendar find(DepartmentId department) {
        String zone = jdbc.sql("SELECT time_zone FROM department_calendars WHERE department_id = :department")
                .param("department", department.value())
                .query(String.class)
                .single();
        var workingDays = jdbc.sql("""
                        SELECT day_of_week, start_time, end_time
                        FROM department_working_hours
                        WHERE department_id = :department
                        """)
                .param("department", department.value())
                .query((rs, rowNum) -> new WorkingDay(
                        DayOfWeek.valueOf(rs.getString("day_of_week")),
                        rs.getObject("start_time", LocalTime.class),
                        rs.getObject("end_time", LocalTime.class)))
                .list();
        var holidays = jdbc.sql("SELECT date, name FROM department_holidays WHERE department_id = :department")
                .param("department", department.value())
                .query((rs, rowNum) -> new Holiday(rs.getObject("date", LocalDate.class), rs.getString("name")))
                .list();
        return new BusinessCalendar(ZoneId.of(zone), workingDays, holidays);
    }

    @Override
    public void save(DepartmentId department, BusinessCalendar calendar) {
        jdbc.sql("DELETE FROM department_calendars WHERE department_id = :department")
                .param("department", department.value())
                .update();
        jdbc.sql("INSERT INTO department_calendars (department_id, time_zone) VALUES (:department, :zone)")
                .param("department", department.value())
                .param("zone", calendar.zone().getId())
                .update();
        for (WorkingDay day : calendar.workingDays()) {
            jdbc.sql("""
                            INSERT INTO department_working_hours (department_id, day_of_week, start_time, end_time)
                            VALUES (:department, :day, :start, :end)
                            """)
                    .param("department", department.value())
                    .param("day", day.day().name())
                    .param("start", day.start())
                    .param("end", day.end())
                    .update();
        }
        for (Holiday holiday : calendar.holidays()) {
            jdbc.sql("""
                            INSERT INTO department_holidays (department_id, date, name)
                            VALUES (:department, :date, :name)
                            """)
                    .param("department", department.value())
                    .param("date", holiday.date())
                    .param("name", holiday.name())
                    .update();
        }
    }
}
