package com.example.backend.alerting.oncall.application;

import com.example.backend.alerting.oncall.domain.OnCallRotation;
import com.example.backend.platform.department.domain.DepartmentId;
import java.util.Optional;

public interface OnCallRotations {

    Optional<OnCallRotation> find(DepartmentId department);

    void save(DepartmentId department, OnCallRotation rotation);

    boolean delete(DepartmentId department);
}
