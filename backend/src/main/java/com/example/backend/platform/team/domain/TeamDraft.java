package com.example.backend.platform.team.domain;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public record TeamDraft(
        String name,
        Set<UserId> members,
        AssignmentMethod assignment,
        @Nullable EmailAddress digestAddress) {

    public static final int NAME_LIMIT = 50;
    public static final int MAX_MEMBERS = 100;
    public static final int ADDRESS_LIMIT = 254;

    public TeamDraft {
        name = Text.required(name, "team name", NAME_LIMIT);
        members = Set.copyOf(members);
        if (members.size() > MAX_MEMBERS) {
            throw new InvalidInputException("a team has at most " + MAX_MEMBERS + " members");
        }
        if (digestAddress != null && digestAddress.value().length() > ADDRESS_LIMIT) {
            throw new InvalidInputException("a digest address has at most " + ADDRESS_LIMIT + " characters");
        }
    }
}
