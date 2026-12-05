package com.example.backend.servicedesk.request.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.BusinessCalendar;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.workflow.domain.StatusCategory;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SlaClockTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    private static final BusinessCalendar CALENDAR = BusinessCalendar.standard();
    private static final Participant REPORTER = new Participant(new UserId(UUID.randomUUID()), "アリス");
    private static final Participant AGENT = new Participant(new UserId(UUID.randomUUID()), "担当者");
    private static final Participant PARTICIPANT = new Participant(new UserId(UUID.randomUUID()), "参加者のお客様");

    private final List<Activity> history = new ArrayList<>();
    private StatusCategory status = StatusCategory.WAITING_FOR_SUPPORT;

    @Test
    void bothClocksRunDuringWorkingHoursFromSubmission() {
        assertThat(measure(Priority.MEDIUM, at(1, 12, 0)))
                .containsExactly(
                        clock(SlaMetric.FIRST_RESPONSE, SlaClock.Phase.RUNNING, Duration.ofHours(4), 120),
                        clock(SlaMetric.RESOLUTION, SlaClock.Phase.RUNNING, Duration.ofHours(16), 120));
    }

    @Test
    void firstPublicReplyOfStaffStopsTheFirstResponseClock() {
        comment(REPORTER, false, at(1, 10, 15));
        comment(PARTICIPANT, false, at(1, 10, 18));
        history.add(new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Rule("自動返信"),
                new ActivityChange.Commented("受け付けました", false),
                at(1, 10, 20)));
        comment(AGENT, true, at(1, 10, 30));
        comment(AGENT, false, at(1, 11, 0));
        comment(AGENT, false, at(1, 11, 30));

        assertThat(measure(Priority.MEDIUM, at(1, 12, 0)))
                .containsExactly(
                        clock(SlaMetric.FIRST_RESPONSE, SlaClock.Phase.STOPPED, Duration.ofHours(4), 60),
                        clock(SlaMetric.RESOLUTION, SlaClock.Phase.RUNNING, Duration.ofHours(16), 120));
    }

    @Test
    void waitingForTheCustomerPausesTheResolutionClock() {
        move(StatusCategory.WAITING_FOR_CUSTOMER, at(1, 11, 0));

        assertThat(resolution(at(1, 15, 0)))
                .isEqualTo(clock(SlaMetric.RESOLUTION, SlaClock.Phase.PAUSED, Duration.ofHours(16), 60));

        move(StatusCategory.WAITING_FOR_SUPPORT, at(1, 14, 0));
        move(StatusCategory.IN_PROGRESS, at(1, 14, 30));

        assertThat(resolution(at(1, 15, 0)))
                .isEqualTo(clock(SlaMetric.RESOLUTION, SlaClock.Phase.RUNNING, Duration.ofHours(16), 120));
    }

    @Test
    void resolvingStopsBothClocksAndReopeningResumesOnlyResolution() {
        move(StatusCategory.RESOLVED, at(1, 11, 0));

        assertThat(measure(Priority.MEDIUM, at(1, 15, 0)))
                .containsExactly(
                        clock(SlaMetric.FIRST_RESPONSE, SlaClock.Phase.STOPPED, Duration.ofHours(4), 60),
                        clock(SlaMetric.RESOLUTION, SlaClock.Phase.STOPPED, Duration.ofHours(16), 60));

        move(StatusCategory.WAITING_FOR_SUPPORT, at(1, 14, 0));
        comment(AGENT, false, at(1, 14, 30));

        assertThat(measure(Priority.MEDIUM, at(1, 15, 0)))
                .containsExactly(
                        clock(SlaMetric.FIRST_RESPONSE, SlaClock.Phase.STOPPED, Duration.ofHours(4), 60),
                        clock(SlaMetric.RESOLUTION, SlaClock.Phase.RUNNING, Duration.ofHours(16), 120));

        move(StatusCategory.RESOLVED, at(1, 16, 0));
        move(StatusCategory.CLOSED, at(1, 17, 0));

        assertThat(resolution(at(2, 12, 0)))
                .isEqualTo(clock(SlaMetric.RESOLUTION, SlaClock.Phase.STOPPED, Duration.ofHours(16), 180));
    }

    @Test
    void replyAfterResolvingDoesNotMoveTheFirstResponse() {
        move(StatusCategory.RESOLVED, at(1, 11, 0));
        comment(AGENT, false, at(1, 12, 0));

        assertThat(measure(Priority.MEDIUM, at(1, 15, 0)).getFirst())
                .isEqualTo(clock(SlaMetric.FIRST_RESPONSE, SlaClock.Phase.STOPPED, Duration.ofHours(4), 60));
    }

    @Test
    void goalsFollowTheCurrentPriorityAndMissingGoalsHaveNoClock() {
        assertThat(measure(Priority.HIGHEST, at(1, 12, 0)))
                .extracting(SlaClock::goal)
                .containsExactly(Duration.ofMinutes(30), Duration.ofHours(4));

        SlaGoals onlyResolution =
                new SlaGoals(List.of(new SlaGoal(SlaMetric.RESOLUTION, Priority.LOW, Duration.ofHours(2))));
        assertThat(SlaClock.measure(request(Priority.LOW), history, onlyResolution, CALENDAR, at(1, 12, 0)))
                .containsExactly(clock(SlaMetric.RESOLUTION, SlaClock.Phase.RUNNING, Duration.ofHours(2), 120));
        assertThat(SlaClock.measure(request(Priority.HIGH), history, onlyResolution, CALENDAR, at(1, 12, 0)))
                .isEmpty();
    }

    private List<SlaClock> measure(Priority priority, Instant now) {
        return SlaClock.measure(request(priority), history, SlaGoals.standard(), CALENDAR, now);
    }

    private SlaClock resolution(Instant now) {
        return measure(Priority.MEDIUM, now).getLast();
    }

    private void comment(Participant actor, boolean internal, Instant when) {
        history.add(new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Person(actor, actor.equals(AGENT)),
                new ActivityChange.Commented("返信", internal),
                when));
    }

    private void move(StatusCategory to, Instant when) {
        history.add(new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Person(AGENT, true),
                new ActivityChange.StatusChanged(TestRequests.label(status), TestRequests.label(to)),
                when));
        status = to;
    }

    private ServiceRequest request(Priority priority) {
        return TestRequests.request(
                new RequestKey(new SupportDeskKey("IT"), 1),
                TestRequests.status(status),
                priority,
                REPORTER,
                null,
                at(1, 10, 0));
    }

    private static SlaClock clock(SlaMetric metric, SlaClock.Phase phase, Duration goal, long elapsedMinutes) {
        return new SlaClock(metric, phase, goal, Duration.ofMinutes(elapsedMinutes));
    }

    private static Instant at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute).atZone(TOKYO).toInstant();
    }
}
