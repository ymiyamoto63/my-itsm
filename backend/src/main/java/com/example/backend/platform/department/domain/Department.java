package com.example.backend.platform.department.domain;

import com.example.backend.platform.identity.domain.UserId;
import java.util.List;

public record Department(DepartmentId id, String name, boolean administersSystem, List<DepartmentMember> members) {

    public Department {
        members = List.copyOf(members);
    }

    public boolean isLedBy(UserId user) {
        return members.stream()
                .anyMatch(member -> member.role() == DepartmentRole.LEAD
                        && member.person().id().equals(user));
    }
}
