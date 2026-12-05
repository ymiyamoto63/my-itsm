package com.example.backend.servicedesk.request.application;

import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.SlaClock;
import java.util.List;
import java.util.Map;

public interface SlaClocks {

    Map<RequestKey, List<SlaClock>> measure(List<ServiceRequest> requests);
}
