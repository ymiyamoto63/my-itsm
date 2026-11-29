package com.example.backend.oncall.application;

import com.example.backend.oncall.domain.OnCallRotation;
import com.example.backend.project.domain.ProjectId;
import java.util.Optional;

public interface OnCallRotations {

    Optional<OnCallRotation> find(ProjectId project);

    void save(ProjectId project, OnCallRotation rotation);

    boolean delete(ProjectId project);
}
