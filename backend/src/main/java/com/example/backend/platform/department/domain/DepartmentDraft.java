package com.example.backend.platform.department.domain;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public record DepartmentDraft(String name, @Nullable UserId head, Set<UserId> members) {

    public static final int NAME_LIMIT = 100;
    public static final int MAX_MEMBERS = 500;

    public DepartmentDraft {
        name = Text.required(name, "department name", NAME_LIMIT);
        members = Set.copyOf(members);
        if (members.size() > MAX_MEMBERS) {
            throw new InvalidInputException("a department has at most " + MAX_MEMBERS + " members");
        }
        if (head != null && !members.contains(head)) {
            throw new InvalidInputException("the head must be a member of the department");
        }
    }
}
