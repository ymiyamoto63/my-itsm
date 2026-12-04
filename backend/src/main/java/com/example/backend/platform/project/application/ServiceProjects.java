package com.example.backend.platform.project.application;

import com.example.backend.platform.project.domain.ProjectDetails;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.ServiceProject;
import java.util.List;
import java.util.Optional;

public interface ServiceProjects {

    List<ServiceProject> findAll();

    Optional<ServiceProject> findByKey(ProjectKey key);

    ServiceProject insert(ProjectKey key, ProjectDetails details);

    void update(ServiceProject project);
}
