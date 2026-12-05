package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.supportdesk.domain.BusinessCalendar;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;

public interface BusinessCalendars {

    BusinessCalendar find(SupportDeskId supportDesk);

    void save(SupportDeskId supportDesk, BusinessCalendar calendar);
}
