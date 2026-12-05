package com.example.backend.platform.itservice.infrastructure;

import com.example.backend.platform.department.application.DepartmentCalendars;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.itservice.application.BusinessCalendars;
import com.example.backend.platform.itservice.domain.ItServiceId;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcBusinessCalendars implements BusinessCalendars {

    private final JdbcClient jdbc;
    private final DepartmentCalendars calendars;

    JdbcBusinessCalendars(JdbcClient jdbc, DepartmentCalendars calendars) {
        this.jdbc = jdbc;
        this.calendars = calendars;
    }

    @Override
    public BusinessCalendar find(ItServiceId itService) {
        UUID department = jdbc.sql("SELECT department_id FROM services WHERE id = :itService")
                .param("itService", itService.value())
                .query(UUID.class)
                .single();
        return calendars.find(new DepartmentId(department));
    }
}
