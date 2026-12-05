package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.EscalationPolicy;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;

public interface EscalationPolicies {

    EscalationPolicy find(SupportDeskId supportDesk);

    void save(SupportDeskId supportDesk, EscalationPolicy policy);
}
