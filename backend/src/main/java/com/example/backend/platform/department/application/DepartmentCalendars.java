package com.example.backend.platform.department.application;

import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.department.domain.DepartmentId;

public interface DepartmentCalendars {

    BusinessCalendar find(DepartmentId department);

    void save(DepartmentId department, BusinessCalendar calendar);
}
