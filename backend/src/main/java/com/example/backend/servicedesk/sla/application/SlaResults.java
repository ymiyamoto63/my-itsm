package com.example.backend.servicedesk.sla.application;

import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.sla.domain.MetricClock;
import com.example.backend.servicedesk.sla.domain.SlaMetricId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

public interface SlaResults {

    Map<RequestId, List<MetricClock>> findFor(Collection<RequestId> requests);

    void keep(RequestId request, List<MetricClock> stopped);

    void forget(RequestId request, Set<SlaMetricId> metrics);

    void forgetAll(RequestId request);
}
