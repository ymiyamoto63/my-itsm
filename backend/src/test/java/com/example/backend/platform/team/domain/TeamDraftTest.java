package com.example.backend.platform.team.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class TeamDraftTest {

    @Test
    @Requirement(id = "R69-0-202")
    void aTeamHasAtMostAHundredMembers() {
        assertThat(new TeamDraft("回線", members(TeamDraft.MAX_MEMBERS), AssignmentMethod.MANUAL, null).members())
                .hasSize(TeamDraft.MAX_MEMBERS);
        assertThatThrownBy(() -> new TeamDraft("回線", members(TeamDraft.MAX_MEMBERS + 1), AssignmentMethod.MANUAL, null))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void aDigestAddressHasAtMostTwoHundredFiftyFourCharacters() {
        String domain = "@example.com";
        EmailAddress longest = new EmailAddress("a".repeat(TeamDraft.ADDRESS_LIMIT - domain.length()) + domain);
        assertThat(new TeamDraft("回線", Set.of(), AssignmentMethod.MANUAL, longest).digestAddress())
                .isEqualTo(longest);
        EmailAddress tooLong = new EmailAddress("a" + longest.value());
        assertThatThrownBy(() -> new TeamDraft("回線", Set.of(), AssignmentMethod.MANUAL, tooLong))
                .isInstanceOf(InvalidInputException.class);
    }

    private static Set<UserId> members(int count) {
        return Stream.generate(() -> new UserId(UUID.randomUUID())).limit(count).collect(Collectors.toSet());
    }
}
