package com.example.backend.alerting.oncall.application;

import com.example.backend.alerting.oncall.domain.OnCallRotation;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import java.util.Optional;

public interface OnCallRotations {

    Optional<OnCallRotation> find(SupportDeskId supportDesk);

    void save(SupportDeskId supportDesk, OnCallRotation rotation);

    boolean delete(SupportDeskId supportDesk);
}
