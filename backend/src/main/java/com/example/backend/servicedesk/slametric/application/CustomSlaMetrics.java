package com.example.backend.servicedesk.slametric.application;

import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.servicedesk.slametric.domain.CustomSlaMetric;
import java.util.List;

public interface CustomSlaMetrics {

    List<CustomSlaMetric> findBySupportDesk(SupportDeskId supportDesk);

    void replace(SupportDeskId supportDesk, List<CustomSlaMetric> metrics);
}
