package com.example.backend.platform.department.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class DepartmentDraftTest {

    @Test
    @Requirement(id = "R69-0-139")
    void aDepartmentHasAtMostFiveHundredMembers() {
        assertThat(new DepartmentDraft("回線部", null, members(DepartmentDraft.MAX_MEMBERS)).members())
                .hasSize(DepartmentDraft.MAX_MEMBERS);
        assertThatThrownBy(() -> new DepartmentDraft("回線部", null, members(DepartmentDraft.MAX_MEMBERS + 1)))
                .isInstanceOf(InvalidInputException.class);
    }

    private static Map<UserId, DepartmentRole> members(int count) {
        return Stream.generate(() -> new UserId(UUID.randomUUID()))
                .limit(count)
                .collect(Collectors.toMap(Function.identity(), id -> DepartmentRole.REGULAR));
    }
}
