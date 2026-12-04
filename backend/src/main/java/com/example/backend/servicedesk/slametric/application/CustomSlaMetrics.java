package com.example.backend.servicedesk.slametric.application;

import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.servicedesk.slametric.domain.CustomSlaMetric;
import java.util.List;

public interface CustomSlaMetrics {

    List<CustomSlaMetric> findByProject(ProjectId project);

    void replace(ProjectId project, List<CustomSlaMetric> metrics);
}
