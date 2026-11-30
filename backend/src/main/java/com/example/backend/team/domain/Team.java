package com.example.backend.team.domain;

import com.example.backend.identity.domain.Participant;
import com.example.backend.project.domain.ProjectKey;
import java.util.List;

public record Team(TeamId id, ProjectKey project, String name, List<Participant> members, AssignmentMethod assignment) {

    public Team {
        members = List.copyOf(members);
    }

    public TeamRef ref() {
        return new TeamRef(id, name);
    }
}
