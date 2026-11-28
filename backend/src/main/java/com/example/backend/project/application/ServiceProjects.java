package com.example.backend.project.application;

import com.example.backend.project.domain.ProjectDetails;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.ServiceProject;
import java.util.List;
import java.util.Optional;

public interface ServiceProjects {

    List<ServiceProject> findAll();

    Optional<ServiceProject> findByKey(ProjectKey key);

    ServiceProject insert(ProjectKey key, ProjectDetails details);

    void update(ServiceProject project);
}
