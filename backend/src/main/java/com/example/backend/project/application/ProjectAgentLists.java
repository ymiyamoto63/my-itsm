package com.example.backend.project.application;

import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectAgents;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.ProjectKey;
import java.util.Set;

public interface ProjectAgentLists {

    ProjectAgents find(ProjectId project);

    void save(ProjectId project, ProjectAgents agents);

    Set<ProjectKey> closedTo(UserId agent);
}
