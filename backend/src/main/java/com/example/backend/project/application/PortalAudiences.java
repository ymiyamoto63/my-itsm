package com.example.backend.project.application;

import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.CustomerReach;
import com.example.backend.project.domain.PortalAudience;
import com.example.backend.project.domain.ProjectId;
import java.util.Set;

public interface PortalAudiences {

    PortalAudience find(ProjectId project);

    void save(ProjectId project, PortalAudience audience);

    Set<ProjectId> admitting(UserId customer);

    CustomerReach reachOf(UserId agent);
}
