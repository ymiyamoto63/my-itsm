package com.example.backend.platform.team.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class TeamDraftTest {

    @Test
    void aTeamHasAtMostAHundredMembers() {
        assertThat(new TeamDraft("回線", members(TeamDraft.MAX_MEMBERS), AssignmentMethod.MANUAL, Set.of()).members())
                .hasSize(TeamDraft.MAX_MEMBERS);
        assertThatThrownBy(() ->
                        new TeamDraft("回線", members(TeamDraft.MAX_MEMBERS + 1), AssignmentMethod.MANUAL, Set.of()))
                .isInstanceOf(InvalidInputException.class);
    }

    private static Set<UserId> members(int count) {
        return Stream.generate(() -> new UserId(UUID.randomUUID())).limit(count).collect(Collectors.toSet());
    }
}
