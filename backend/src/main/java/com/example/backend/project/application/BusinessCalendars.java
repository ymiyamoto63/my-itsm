package com.example.backend.project.application;

import com.example.backend.project.domain.BusinessCalendar;
import com.example.backend.project.domain.ProjectId;

public interface BusinessCalendars {

    BusinessCalendar find(ProjectId project);

    void save(ProjectId project, BusinessCalendar calendar);
}
