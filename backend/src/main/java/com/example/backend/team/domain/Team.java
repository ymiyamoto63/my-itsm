package com.example.backend.team.domain;

import com.example.backend.identity.domain.Participant;
import com.example.backend.project.domain.ProjectKey;
import java.util.List;

public record Team(
        TeamId id,
        ProjectKey project,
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
