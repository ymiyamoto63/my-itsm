package com.example.backend.slametric.application;

import com.example.backend.project.domain.ProjectId;
import com.example.backend.slametric.domain.CustomSlaMetric;
import java.util.List;

public interface CustomSlaMetrics {

    List<CustomSlaMetric> findByProject(ProjectId project);

    void replace(ProjectId project, List<CustomSlaMetric> metrics);
}
