package com.example.backend.team.application;

import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.team.domain.Rotation;
import com.example.backend.team.domain.Team;
import com.example.backend.team.domain.TeamDraft;
import com.example.backend.team.domain.TeamId;
import com.example.backend.team.domain.TeamRef;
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
