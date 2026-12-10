package com.example.backend.platform.department.domain;

import com.example.backend.platform.identity.domain.UserId;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record Department(
        DepartmentId id,
        String name,
        boolean administersSystem,
        @Nullable PortalUrl portalUrl,
        List<DepartmentMember> members) {

    public Department {
        members = List.copyOf(members);
    }

    public boolean hasMember(UserId user) {
        return members.stream().anyMatch(member -> member.person().id().equals(user));
    }

    public boolean letsShareDocuments(UserId user) {
        return members.stream()
                .anyMatch(member -> member.role() != DepartmentRole.CONTRACT
                        && member.person().id().equals(user));
    }

    public boolean isLedBy(UserId user) {
        return members.stream()
                .anyMatch(member -> member.role() == DepartmentRole.LEAD
                        && member.person().id().equals(user));
    }
}
