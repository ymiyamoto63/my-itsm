package com.example.backend.request.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.BusinessCalendar;
import com.example.backend.project.domain.ProjectKey;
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

    private final List<Activity> history = new ArrayList<>();
    private RequestStatus status = RequestStatus.WAITING_FOR_SUPPORT;

    @Test
    void bothClocksRunDuringWorkingHoursFromSubmission() {
        assertThat(measure(Priority.MEDIUM, at(1, 12, 0)))
                .containsExactly(
                        clock(SlaMetric.FIRST_RESPONSE, SlaClock.Phase.RUNNING, Duration.ofHours(4), 120),
                        clock(SlaMetric.RESOLUTION, SlaClock.Phase.RUNNING, Duration.ofHours(16), 120));
    }

    @Test
    void firstPublicReplyFromSomeoneElseStopsTheFirstResponseClock() {
        comment(REPORTER, false, at(1, 10, 15));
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
        move(RequestStatus.WAITING_FOR_CUSTOMER, at(1, 11, 0));

        assertThat(resolution(at(1, 15, 0)))
                .isEqualTo(clock(SlaMetric.RESOLUTION, SlaClock.Phase.PAUSED, Duration.ofHours(16), 60));

        move(RequestStatus.WAITING_FOR_SUPPORT, at(1, 14, 0));
        move(RequestStatus.IN_PROGRESS, at(1, 14, 30));

        assertThat(resolution(at(1, 15, 0)))
                .isEqualTo(clock(SlaMetric.RESOLUTION, SlaClock.Phase.RUNNING, Duration.ofHours(16), 120));
    }

    @Test
    void resolvingStopsBothClocksAndReopeningResumesOnlyResolution() {
        move(RequestStatus.RESOLVED, at(1, 11, 0));

        assertThat(measure(Priority.MEDIUM, at(1, 15, 0)))
                .containsExactly(
                        clock(SlaMetric.FIRST_RESPONSE, SlaClock.Phase.STOPPED, Duration.ofHours(4), 60),
                        clock(SlaMetric.RESOLUTION, SlaClock.Phase.STOPPED, Duration.ofHours(16), 60));

        move(RequestStatus.WAITING_FOR_SUPPORT, at(1, 14, 0));
        comment(AGENT, false, at(1, 14, 30));

        assertThat(measure(Priority.MEDIUM, at(1, 15, 0)))
                .containsExactly(
                        clock(SlaMetric.FIRST_RESPONSE, SlaClock.Phase.STOPPED, Duration.ofHours(4), 60),
                        clock(SlaMetric.RESOLUTION, SlaClock.Phase.RUNNING, Duration.ofHours(16), 120));

        move(RequestStatus.RESOLVED, at(1, 16, 0));
        move(RequestStatus.CLOSED, at(1, 17, 0));

        assertThat(resolution(at(2, 12, 0)))
                .isEqualTo(clock(SlaMetric.RESOLUTION, SlaClock.Phase.STOPPED, Duration.ofHours(16), 180));
    }

    @Test
    void replyAfterResolvingDoesNotMoveTheFirstResponse() {
        move(RequestStatus.RESOLVED, at(1, 11, 0));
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
        history.add(new Activity(actor, new ActivityChange.Commented("返信", internal), when));
    }

    private void move(RequestStatus to, Instant when) {
        history.add(new Activity(AGENT, new ActivityChange.StatusChanged(status, to), when));
        status = to;
    }

    private ServiceRequest request(Priority priority) {
        return new ServiceRequest(
                new RequestId(UUID.randomUUID()),
                new RequestKey(new ProjectKey("IT"), 1),
                "相談",
                new RequestContent("PC が動かない", "", List.of()),
                status,
                priority,
                REPORTER,
                null,
                null,
                at(1, 10, 0),
                at(1, 10, 0));
    }

    private static SlaClock clock(SlaMetric metric, SlaClock.Phase phase, Duration goal, long elapsedMinutes) {
        return new SlaClock(metric, phase, goal, Duration.ofMinutes(elapsedMinutes));
    }

    private static Instant at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute).atZone(TOKYO).toInstant();
    }
}
