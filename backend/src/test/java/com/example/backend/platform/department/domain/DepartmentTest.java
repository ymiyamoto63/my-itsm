package com.example.backend.platform.department.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DepartmentTest {

    private final UserId lead = new UserId(UUID.randomUUID());
    private final UserId contractor = new UserId(UUID.randomUUID());
    private final Department department = new Department(
            new DepartmentId(UUID.randomUUID()),
            "ネットワーク部",
            false,
            null,
            List.of(
                    new DepartmentMember(new Participant(lead, "責任者"), DepartmentRole.LEAD),
                    new DepartmentMember(new Participant(contractor, "派遣"), DepartmentRole.CONTRACT)));

    @Test
    void everyRoleIsAMemberButOnlyLeadsLead() {
        assertThat(department.hasMember(lead)).isTrue();
        assertThat(department.hasMember(contractor)).isTrue();
        assertThat(department.hasMember(new UserId(UUID.randomUUID()))).isFalse();
        assertThat(department.isLedBy(lead)).isTrue();
        assertThat(department.isLedBy(contractor)).isFalse();
    }
}
