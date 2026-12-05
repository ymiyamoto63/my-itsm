package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.EscalationPolicy;
import com.example.backend.platform.department.domain.DepartmentId;

public interface EscalationPolicies {

    EscalationPolicy find(DepartmentId department);

    void save(DepartmentId department, EscalationPolicy policy);
}
