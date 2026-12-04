package com.example.backend.platform.project.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.project.domain.ProjectAgents;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import java.util.Set;

public interface ProjectAgentLists {

    ProjectAgents find(ProjectId project);

    void save(ProjectId project, ProjectAgents agents);

    Set<ProjectKey> closedTo(UserId agent);
}
