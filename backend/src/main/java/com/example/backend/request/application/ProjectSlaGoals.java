package com.example.backend.request.application;

import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.request.domain.SlaGoals;
import java.util.Map;

public interface ProjectSlaGoals {

    SlaGoals find(ProjectId project);

    void save(ProjectId project, SlaGoals goals);

    SlaGoals findForType(RequestTypeId type);

    Map<RequestTypeId, SlaGoals> findTypeGoals(ProjectId project);

    void saveForType(RequestTypeId type, SlaGoals goals);
}
