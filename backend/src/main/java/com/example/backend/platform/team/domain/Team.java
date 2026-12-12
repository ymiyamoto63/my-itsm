package com.example.backend.platform.team.domain;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record Team(
        TeamId id,
        DepartmentId department,
        String name,
        List<Participant> members,
        AssignmentMethod assignment,
        @Nullable EmailAddress digestAddress) {

    public Team {
        members = List.copyOf(members);
    }

    public TeamRef ref() {
        return new TeamRef(id, name);
    }
}
