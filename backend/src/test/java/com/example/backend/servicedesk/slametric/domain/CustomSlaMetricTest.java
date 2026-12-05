package com.example.backend.servicedesk.slametric.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.BusinessCalendar;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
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
import com.example.backend.shared.domain.InvalidInputException;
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

class CustomSlaMetricTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    private static final BusinessCalendar CALENDAR = BusinessCalendar.standard();
    private static final Participant REPORTER = new Participant(new UserId(UUID.randomUUID()), "アリス");
    private static final Participant AGENT = new Participant(new UserId(UUID.randomUUID()), "担当者");
    private static final Participant PARTICIPANT = new Participant(new UserId(UUID.randomUUID()), "参加者のお客様");
    private static final Duration GOAL = Duration.ofHours(2);

    private final List<Activity> history = new ArrayList<>();
    private StatusCategory status = StatusCategory.WAITING_FOR_SUPPORT;

    @Test
    void aClockFromSubmissionStopsAtTheFirstReplyOfStaff() {
        CustomSlaMetric metric = metric(SlaStart.REQUEST_CREATED, SlaStop.FIRST_REPLY, Set.of());
        comment(REPORTER, false, at(10, 10));
        comment(PARTICIPANT, false, at(10, 15));
        comment(AGENT, true, at(10, 20));
        comment(AGENT, false, at(10, 40));
        comment(AGENT, false, at(11, 0));

        assertThat(measure(metric, at(12, 0))).contains(clock(SlaClock.Phase.STOPPED, 40));
    }

    @Test
    void aClockFromTheStartOfWorkWaitsUntilWorkStartsAndPausesWhileWaitingForTheCustomer() {
        CustomSlaMetric metric =
                metric(SlaStart.WORK_STARTED, SlaStop.RESOLVED, Set.of(StatusCategory.WAITING_FOR_CUSTOMER));
        assertThat(measure(metric, at(11, 0))).isEmpty();

        move(StatusCategory.IN_PROGRESS, at(11, 0));
        move(StatusCategory.WAITING_FOR_CUSTOMER, at(11, 30));
        assertThat(measure(metric, at(13, 0))).contains(clock(SlaClock.Phase.PAUSED, 30));

        move(StatusCategory.IN_PROGRESS, at(14, 0));
        assertThat(measure(metric, at(15, 0))).contains(clock(SlaClock.Phase.RUNNING, 90));

        move(StatusCategory.RESOLVED, at(16, 0));
        assertThat(measure(metric, at(17, 0))).contains(clock(SlaClock.Phase.STOPPED, 150));
    }

    @Test
    void aClockToTheStartOfWorkStopsWhenWorkStartsOrTheRequestIsResolved() {
        CustomSlaMetric metric = metric(SlaStart.REQUEST_CREATED, SlaStop.WORK_STARTED, Set.of());
        move(StatusCategory.IN_PROGRESS, at(10, 45));
        assertThat(measure(metric, at(12, 0))).contains(clock(SlaClock.Phase.STOPPED, 45));

        history.clear();
        status = StatusCategory.WAITING_FOR_SUPPORT;
        move(StatusCategory.RESOLVED, at(10, 30));
        move(StatusCategory.IN_PROGRESS, at(11, 0));
        assertThat(measure(metric, at(12, 0))).contains(clock(SlaClock.Phase.STOPPED, 30));
    }

    @Test
    void aRequestWithoutAGoalForItsPriorityHasNoClock() {
        CustomSlaMetric metric = new CustomSlaMetric(
                "作業開始まで", SlaStart.REQUEST_CREATED, SlaStop.WORK_STARTED, Set.of(), Map.of(Priority.HIGH, GOAL));

        assertThat(measure(metric, at(12, 0))).isEmpty();
    }

    @Test
    void aMetricHasANameSensibleConditionsAndValidGoals() {
        CustomSlaMetric metric = new CustomSlaMetric(
                " 作業開始まで ",
                SlaStart.REQUEST_CREATED,
                SlaStop.WORK_STARTED,
                Set.of(StatusCategory.WAITING_FOR_CUSTOMER),
                Map.of(Priority.LOW, GOAL, Priority.HIGHEST, Duration.ofMinutes(30)));
        assertThat(metric.name()).isEqualTo("作業開始まで");
        assertThat(metric.orderedGoals())
                .containsExactly(Map.entry(Priority.HIGHEST, Duration.ofMinutes(30)), Map.entry(Priority.LOW, GOAL));

        assertThatThrownBy(() -> metric(SlaStart.WORK_STARTED, SlaStop.WORK_STARTED, Set.of()))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("指標 cannot start and stop when work starts");
        assertThatThrownBy(() -> metric(SlaStart.REQUEST_CREATED, SlaStop.RESOLVED, Set.of(StatusCategory.CLOSED)))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("指標 can pause only in open statuses");
        assertThatThrownBy(() -> new CustomSlaMetric(
                        "指標",
                        SlaStart.REQUEST_CREATED,
                        SlaStop.RESOLVED,
                        Set.of(),
                        Map.of(Priority.LOW, Duration.ZERO)))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(
                        () -> new CustomSlaMetric(" ", SlaStart.REQUEST_CREATED, SlaStop.RESOLVED, Set.of(), Map.of()))
                .isInstanceOf(InvalidInputException.class);
    }

    private static CustomSlaMetric metric(SlaStart start, SlaStop stop, Set<StatusCategory> pausedIn) {
        return new CustomSlaMetric("指標", start, stop, pausedIn, Map.of(Priority.MEDIUM, GOAL));
    }

    private Optional<CustomSlaClock> measure(CustomSlaMetric metric, Instant now) {
        return metric.measure(request(), history, CALENDAR, now);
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

    private ServiceRequest request() {
        return TestRequests.request(
                new RequestKey(new SupportDeskKey("IT"), 1),
                TestRequests.status(status),
                Priority.MEDIUM,
                REPORTER,
                null,
                at(10, 0));
    }

    private static CustomSlaClock clock(SlaClock.Phase phase, long elapsedMinutes) {
        return new CustomSlaClock("指標", phase, GOAL, Duration.ofMinutes(elapsedMinutes));
    }

    private static Instant at(int hour, int minute) {
        return LocalDateTime.of(2026, 12, 1, hour, minute).atZone(TOKYO).toInstant();
    }
}
