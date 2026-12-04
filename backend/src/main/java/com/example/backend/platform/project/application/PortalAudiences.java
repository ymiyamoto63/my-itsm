package com.example.backend.platform.project.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.project.domain.CustomerReach;
import com.example.backend.platform.project.domain.PortalAudience;
import com.example.backend.platform.project.domain.ProjectId;
import java.util.Set;

public interface PortalAudiences {

    PortalAudience find(ProjectId project);

    void save(ProjectId project, PortalAudience audience);

    Set<ProjectId> admitting(UserId customer);

    CustomerReach reachOf(UserId agent);
}
