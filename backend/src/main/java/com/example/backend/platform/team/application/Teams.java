package com.example.backend.platform.team.application;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.team.domain.Rotation;
import com.example.backend.platform.team.domain.Team;
import com.example.backend.platform.team.domain.TeamDraft;
import com.example.backend.platform.team.domain.TeamId;
import java.util.List;
import java.util.Optional;

public interface Teams {

    List<Team> findByDepartment(DepartmentId department);

    Optional<Team> findById(TeamId id);

    List<Team> findByMember(UserId member);

    List<Team> findWithDigestAddress();

    int countByDepartment(DepartmentId department);

    Team insert(DepartmentId department, TeamDraft draft);

    Team update(TeamId id, TeamDraft draft);

    void delete(TeamId id);

    Optional<Rotation> lockRotation(TeamId id);

    void recordAssignment(TeamId id, UserId assignee);

    void removeMembersOutsideDepartments();
}
