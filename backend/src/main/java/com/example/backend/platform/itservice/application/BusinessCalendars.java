package com.example.backend.platform.itservice.application;

import com.example.backend.platform.itservice.domain.BusinessCalendar;
import com.example.backend.platform.itservice.domain.ItServiceId;

public interface BusinessCalendars {

    BusinessCalendar find(ItServiceId itService);

    void save(ItServiceId itService, BusinessCalendar calendar);
}
