package com.example.backend.platform.team.domain;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.Set;

public record TeamDraft(
        String name, Set<UserId> members, AssignmentMethod assignment, Set<RequestTypeId> requestTypes) {

    public static final int NAME_LIMIT = 50;
    public static final int MAX_MEMBERS = 100;

    public TeamDraft {
        name = Text.required(name, "team name", NAME_LIMIT);
        members = Set.copyOf(members);
        requestTypes = Set.copyOf(requestTypes);
        if (members.size() > MAX_MEMBERS) {
            throw new InvalidInputException("a team has at most " + MAX_MEMBERS + " members");
        }
    }
}
