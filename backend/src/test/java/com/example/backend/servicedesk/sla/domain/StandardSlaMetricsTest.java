package com.example.backend.servicedesk.sla.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.ActivityId;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.request.domain.TestRequests;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StandardSlaMetricsTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    private static final BusinessCalendar CALENDAR = BusinessCalendar.standard();
    private static final Participant REPORTER = new Participant(new UserId(UUID.randomUUID()), "アリス");
    private static final Participant AGENT = new Participant(new UserId(UUID.randomUUID()), "担当者");
    private static final Participant PARTICIPANT = new Participant(new UserId(UUID.randomUUID()), "参加者のお客様");

    private final List<Activity> history = new ArrayList<>();
    private StatusCategory status = StatusCategory.WAITING_FOR_SUPPORT;

    @Test
    @Requirement(id = "R69-0-102")
    void bothClocksRunDuringWorkingHoursFromSubmission() {
        assertThat(measure(Priority.MEDIUM, at(1, 12, 0)))
                .containsExactly(
                        clock("初回応答", SlaClock.Phase.RUNNING, Duration.ofHours(4), 120),
                        clock("解決", SlaClock.Phase.RUNNING, Duration.ofHours(16), 120));
    }

    @Test
    @Requirement(id = "R69-0-103", value = "「初回応答」はスタッフの最初の公開の返信で止まり、お客様の返信・社内メモ・自動の返信では止まらず、解決の後の返信でも変わらない")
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
                        clock("初回応答", SlaClock.Phase.STOPPED, Duration.ofHours(4), 60),
                        clock("解決", SlaClock.Phase.RUNNING, Duration.ofHours(16), 120));
    }

    @Test
    @Requirement(id = "R69-0-104")
    void waitingForTheCustomerPausesTheResolutionClock() {
        move(StatusCategory.WAITING_FOR_CUSTOMER, at(1, 11, 0));

        assertThat(resolution(at(1, 15, 0))).isEqualTo(clock("解決", SlaClock.Phase.PAUSED, Duration.ofHours(16), 60));

        move(StatusCategory.WAITING_FOR_SUPPORT, at(1, 14, 0));
        move(StatusCategory.IN_PROGRESS, at(1, 14, 30));

        assertThat(resolution(at(1, 15, 0))).isEqualTo(clock("解決", SlaClock.Phase.RUNNING, Duration.ofHours(16), 120));
    }

    @Test
    @Requirement(id = "R69-0-104", value = "「解決」はお客様の返信待ちの間止まり、解決で止まって、再オープンすると「解決」だけが進み直す")
    void resolvingStopsBothClocksAndReopeningResumesOnlyResolution() {
        move(StatusCategory.RESOLVED, at(1, 11, 0));

        assertThat(measure(Priority.MEDIUM, at(1, 15, 0)))
                .containsExactly(
                        clock("初回応答", SlaClock.Phase.STOPPED, Duration.ofHours(4), 60),
                        clock("解決", SlaClock.Phase.STOPPED, Duration.ofHours(16), 60));

        move(StatusCategory.WAITING_FOR_SUPPORT, at(1, 14, 0));
        comment(AGENT, false, at(1, 14, 30));

        assertThat(measure(Priority.MEDIUM, at(1, 15, 0)))
                .containsExactly(
                        clock("初回応答", SlaClock.Phase.STOPPED, Duration.ofHours(4), 60),
                        clock("解決", SlaClock.Phase.RUNNING, Duration.ofHours(16), 120));

        move(StatusCategory.RESOLVED, at(1, 16, 0));
        move(StatusCategory.CLOSED, at(1, 17, 0));

        assertThat(resolution(at(2, 12, 0))).isEqualTo(clock("解決", SlaClock.Phase.STOPPED, Duration.ofHours(16), 180));
    }

    @Test
    @Requirement(id = "R69-0-103")
    void replyAfterResolvingDoesNotMoveTheFirstResponse() {
        move(StatusCategory.RESOLVED, at(1, 11, 0));
        comment(AGENT, false, at(1, 12, 0));

        assertThat(measure(Priority.MEDIUM, at(1, 15, 0)).getFirst())
                .isEqualTo(clock("初回応答", SlaClock.Phase.STOPPED, Duration.ofHours(4), 60));
    }

    @Test
    @Requirement(id = "R69-0-106")
    void goalsFollowTheCurrentPriorityAndMissingGoalsHaveNoClock() {
        assertThat(measure(Priority.HIGHEST, at(1, 12, 0)))
                .extracting(SlaClock::goal)
                .containsExactly(Duration.ofMinutes(30), Duration.ofHours(4));

        SlaMetric onlyLow = new SlaMetric(
                null,
                "解決",
                SlaStart.REQUEST_CREATED,
                SlaStop.RESOLVED,
                Set.of(StatusCategory.WAITING_FOR_CUSTOMER),
                Map.of(Priority.LOW, Duration.ofHours(2)));
        assertThat(onlyLow.measure(request(Priority.LOW), history, CALENDAR, at(1, 12, 0)))
                .contains(clock("解決", SlaClock.Phase.RUNNING, Duration.ofHours(2), 120));
        assertThat(onlyLow.measure(request(Priority.HIGH), history, CALENDAR, at(1, 12, 0)))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-102")
    void standardGoalsTightenWithPriority() {
        assertThat(SlaMetric.standard()).extracting(SlaMetric::name).containsExactly("初回応答", "解決");
        assertThat(SlaMetric.standard().getFirst().orderedGoals())
                .extracting(Map.Entry::getValue)
                .containsExactly(
                        Duration.ofMinutes(30),
                        Duration.ofHours(1),
                        Duration.ofHours(4),
                        Duration.ofHours(8),
                        Duration.ofHours(16));
        assertThat(SlaMetric.standard().getLast().orderedGoals())
                .extracting(Map.Entry::getValue)
                .containsExactly(
                        Duration.ofHours(4),
                        Duration.ofHours(8),
                        Duration.ofHours(16),
                        Duration.ofHours(40),
                        Duration.ofHours(80));
    }

    private List<SlaClock> measure(Priority priority, Instant now) {
        return SlaMetric.standard().stream()
                .map(metric -> metric.measure(request(priority), history, CALENDAR, now))
                .flatMap(Optional::stream)
                .toList();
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
                new RequestKey(new ItServiceKey("IT"), 1),
                TestRequests.status(status),
                priority,
                REPORTER,
                null,
                at(1, 10, 0));
    }

    private static SlaClock clock(String metric, SlaClock.Phase phase, Duration goal, long elapsedMinutes) {
        return new SlaClock(metric, phase, goal, Duration.ofMinutes(elapsedMinutes));
    }

    private static Instant at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute).atZone(TOKYO).toInstant();
    }
}
