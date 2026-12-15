package com.example.backend.itsm.change.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.ChangeRisk;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.TestRequests;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChangePlanTest {

    private static final Instant NOON = Instant.parse("2030-04-01T12:00:00Z");

    @Test
    @Requirement(id = "R69-0-335")
    void aChangeEndsAfterItStartsAndLastsAtMostThirtyDays() {
        assertThat(plan(0, 1).end()).isEqualTo(hour(1));
        assertThat(plan(0, 30 * 24).risk()).isEqualTo(ChangeRisk.LOW);
        assertThatThrownBy(() -> plan(1, 1)).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> plan(2, 1)).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> plan(0, 30 * 24 + 1)).isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-337")
    void changesOverlapWhenTheirWindowsShareTime() {
        assertThat(plan(0, 4).overlaps(plan(3, 6))).isTrue();
        assertThat(plan(3, 6).overlaps(plan(0, 4))).isTrue();
        assertThat(plan(0, 10).overlaps(plan(2, 3))).isTrue();
        assertThat(plan(0, 4).overlaps(plan(4, 6))).isFalse();
        assertThat(plan(4, 6).overlaps(plan(0, 4))).isFalse();
    }

    @Test
    @Requirement(id = "R69-0-337")
    void theScheduleListsTheShownChangesInPlanOrderWithTheOnesTheyOverlap() {
        ServiceRequest first = request(1);
        ServiceRequest second = request(2);
        ServiceRequest hidden = request(3);
        ServiceRequest third = request(4);
        Map<RequestKey, ChangePlan> plans = new LinkedHashMap<>();
        plans.put(first.key(), plan(0, 4));
        plans.put(second.key(), new ChangePlan(ChangeRisk.HIGH, hour(3), hour(6)));
        plans.put(hidden.key(), plan(3, 4));
        plans.put(third.key(), plan(5, 8));

        List<ScheduledChange> schedule = ScheduledChange.of(plans, List.of(third, second, first));

        assertThat(schedule).extracting(ScheduledChange::request).containsExactly(first, second, third);
        assertThat(schedule)
                .extracting(ScheduledChange::plan)
                .containsExactly(plans.get(first.key()), plans.get(second.key()), plans.get(third.key()));
        assertThat(schedule)
                .extracting(ScheduledChange::overlaps)
                .containsExactly(List.of(second.key()), List.of(first.key(), third.key()), List.of(second.key()));
    }

    private static Instant hour(int hours) {
        return NOON.plusSeconds(3600L * hours);
    }

    private static ChangePlan plan(int start, int end) {
        return new ChangePlan(ChangeRisk.LOW, hour(start), hour(end));
    }

    private static ServiceRequest request(int number) {
        return TestRequests.request(
                new RequestKey(new ItServiceKey("IT"), number),
                TestRequests.status(StatusCategory.IN_PROGRESS),
                Priority.MEDIUM,
                new Participant(new UserId(UUID.randomUUID()), "アリス"),
                null,
                NOON);
    }
}
