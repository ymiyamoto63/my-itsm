package com.example.backend.request.application;

import com.example.backend.project.domain.ProjectId;
import com.example.backend.request.domain.SlaGoals;

public interface ProjectSlaGoals {

    SlaGoals find(ProjectId project);

    void save(ProjectId project, SlaGoals goals);
}
