package com.example.backend.alerting.oncall.application;

import com.example.backend.alerting.oncall.domain.OnCallRotation;
import com.example.backend.platform.itservice.domain.ItServiceId;
import java.util.Optional;

public interface OnCallRotations {

    Optional<OnCallRotation> find(ItServiceId itService);

    void save(ItServiceId itService, OnCallRotation rotation);

    boolean delete(ItServiceId itService);
}
