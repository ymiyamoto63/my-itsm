package com.example.backend.servicedesk.request.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.workflow.domain.ApprovalScope;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChangePlanTest {

    private static final Instant NOON = Instant.parse("2030-04-01T12:00:00Z");

    @Test
    void aChangeEndsAfterItStartsAndLastsAtMostThirtyDays() {
        assertThat(plan(0, 1).end()).isEqualTo(hour(1));
        assertThat(plan(0, 30 * 24).risk()).isEqualTo(ChangeRisk.LOW);
        assertThatThrownBy(() -> plan(1, 1)).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> plan(2, 1)).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> plan(0, 30 * 24 + 1)).isInstanceOf(InvalidInputException.class);
    }

    @Test
    void changesOverlapWhenTheirWindowsShareTime() {
        assertThat(plan(0, 4).overlaps(plan(3, 6))).isTrue();
        assertThat(plan(3, 6).overlaps(plan(0, 4))).isTrue();
        assertThat(plan(0, 10).overlaps(plan(2, 3))).isTrue();
        assertThat(plan(0, 4).overlaps(plan(4, 6))).isFalse();
        assertThat(plan(4, 6).overlaps(plan(0, 4))).isFalse();
    }

    @Test
    void aHighRiskScopeCoversOnlyHighRiskChanges() {
        ServiceRequest unplanned = request(1);

        assertThat(unplanned.fallsUnder(ApprovalScope.EVERY_REQUEST)).isTrue();
        assertThat(unplanned.fallsUnder(ApprovalScope.HIGH_RISK_CHANGES)).isFalse();
        assertThat(planned(1, ChangeRisk.MEDIUM, 0, 1).fallsUnder(ApprovalScope.HIGH_RISK_CHANGES))
                .isFalse();
        assertThat(planned(1, ChangeRisk.HIGH, 0, 1).fallsUnder(ApprovalScope.HIGH_RISK_CHANGES))
                .isTrue();
    }

    @Test
    void theScheduleListsPlannedChangesWithTheOnesTheyOverlap() {
        ServiceRequest first = planned(1, ChangeRisk.LOW, 0, 4);
        ServiceRequest second = planned(2, ChangeRisk.HIGH, 3, 6);
        ServiceRequest third = planned(3, ChangeRisk.LOW, 5, 8);

        List<ScheduledChange> schedule = ScheduledChange.of(List.of(first, request(4), second, third));

        assertThat(schedule).extracting(ScheduledChange::request).containsExactly(first, second, third);
        assertThat(schedule)
                .extracting(ScheduledChange::plan)
                .containsExactly(first.changePlan(), second.changePlan(), third.changePlan());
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
                new RequestKey(new SupportDeskKey("IT"), number),
                TestRequests.status(StatusCategory.IN_PROGRESS),
                Priority.MEDIUM,
                new Participant(new UserId(UUID.randomUUID()), "アリス"),
                null,
                NOON);
    }

    private static ServiceRequest planned(int number, ChangeRisk risk, int start, int end) {
        return TestRequests.planned(request(number), new ChangePlan(risk, hour(start), hour(end)));
    }
}
