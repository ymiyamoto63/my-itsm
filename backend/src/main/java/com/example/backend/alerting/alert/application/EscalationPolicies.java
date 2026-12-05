package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.EscalationPolicy;
import com.example.backend.platform.itservice.domain.ItServiceId;

public interface EscalationPolicies {

    EscalationPolicy find(ItServiceId itService);

    void save(ItServiceId itService, EscalationPolicy policy);
}
