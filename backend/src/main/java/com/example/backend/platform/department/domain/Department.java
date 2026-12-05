package com.example.backend.platform.department.domain;

import com.example.backend.platform.identity.domain.Participant;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record Department(
        DepartmentId id, String name, @Nullable Participant head, List<Participant> members) {

    public Department {
        members = List.copyOf(members);
    }
}
