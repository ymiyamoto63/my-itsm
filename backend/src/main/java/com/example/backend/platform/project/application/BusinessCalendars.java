package com.example.backend.platform.project.application;

import com.example.backend.platform.project.domain.BusinessCalendar;
import com.example.backend.platform.project.domain.ProjectId;

public interface BusinessCalendars {

    BusinessCalendar find(ProjectId project);

    void save(ProjectId project, BusinessCalendar calendar);
}
