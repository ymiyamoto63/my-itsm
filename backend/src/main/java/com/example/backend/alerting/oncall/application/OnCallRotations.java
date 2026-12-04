package com.example.backend.alerting.oncall.application;

import com.example.backend.alerting.oncall.domain.OnCallRotation;
import com.example.backend.platform.project.domain.ProjectId;
import java.util.Optional;

public interface OnCallRotations {

    Optional<OnCallRotation> find(ProjectId project);

    void save(ProjectId project, OnCallRotation rotation);

    boolean delete(ProjectId project);
}
