package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import java.util.Map;

public interface ProjectSlaGoals {

    SlaGoals find(ProjectId project);

    void save(ProjectId project, SlaGoals goals);

    SlaGoals findForType(RequestTypeId type);

    Map<RequestTypeId, SlaGoals> findTypeGoals(ProjectId project);

    void saveForType(RequestTypeId type, SlaGoals goals);
}
