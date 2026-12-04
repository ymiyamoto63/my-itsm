package com.example.backend.platform.team.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.platform.team.domain.Rotation;
import com.example.backend.platform.team.domain.Team;
import com.example.backend.platform.team.domain.TeamDraft;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.team.domain.TeamRef;
import java.util.List;
import java.util.Optional;

public interface Teams {

    List<Team> findByProject(ProjectId project);

    Optional<Team> findById(TeamId id);

    int countByProject(ProjectId project);

    Team insert(ProjectId project, TeamDraft draft);

    Team update(TeamId id, TeamDraft draft);

    void delete(TeamId id);

    Optional<TeamRef> findByRequestType(RequestTypeId type);

    Optional<Rotation> lockRotation(TeamId id);

    void recordAssignment(TeamId id, UserId assignee);
}
