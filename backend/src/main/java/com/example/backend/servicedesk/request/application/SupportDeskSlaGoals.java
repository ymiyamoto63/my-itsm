package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import java.util.Map;

public interface SupportDeskSlaGoals {

    SlaGoals find(SupportDeskId supportDesk);

    void save(SupportDeskId supportDesk, SlaGoals goals);

    SlaGoals findForType(RequestTypeId type);

    Map<RequestTypeId, SlaGoals> findTypeGoals(SupportDeskId supportDesk);

    void saveForType(RequestTypeId type, SlaGoals goals);
}
