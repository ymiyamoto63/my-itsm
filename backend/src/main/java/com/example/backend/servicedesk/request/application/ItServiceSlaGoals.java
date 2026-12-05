package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import java.util.Map;

public interface ItServiceSlaGoals {

    SlaGoals find(ItServiceId itService);

    void save(ItServiceId itService, SlaGoals goals);

    SlaGoals findForType(RequestTypeId type);

    Map<RequestTypeId, SlaGoals> findTypeGoals(ItServiceId itService);

    void saveForType(RequestTypeId type, SlaGoals goals);
}
