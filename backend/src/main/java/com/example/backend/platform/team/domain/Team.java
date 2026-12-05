package com.example.backend.platform.team.domain;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.Participant;
import java.util.List;

public record Team(
        TeamId id,
        DepartmentId department,
        String name,
        List<Participant> members,
        AssignmentMethod assignment,
        List<HandledRequestType> requestTypes) {

    public Team {
        members = List.copyOf(members);
        requestTypes = List.copyOf(requestTypes);
    }

    public TeamRef ref() {
        return new TeamRef(id, name);
    }
}
