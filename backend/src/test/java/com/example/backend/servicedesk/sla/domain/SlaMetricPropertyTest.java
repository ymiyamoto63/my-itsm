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
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.constraints.IntRange;

class SlaMetricPropertyTest {

    private static final Participant REPORTER = new Participant(new UserId(new UUID(0, 1)), "アリス");
    private static final Participant AGENT = new Participant(new UserId(new UUID(0, 2)), "担当者");
    private static final Instant CREATED = Instant.parse("2026-03-02T00:00:00Z");
    private static final BusinessCalendar AROUND_THE_CLOCK = BusinessCalendar.aroundTheClock(ZoneId.of("UTC"));
    private static final int TWO_DAYS = 2 * 24 * 60;

    sealed interface Step {
        int gap();
    }

    record Move(int gap, StatusCategory to) implements Step {}

    record Reply(int gap) implements Step {}

    record Story(ServiceRequest request, List<Activity> history, Instant end) {}

    @Property(seed = "20261206", tries = 1)
    @Requirement(id = "I4", value = "SLA の経過時間は減らず、受け付けからの営業時間を超えず、動いている時計だけが進む")
    void elapsedTimeNeverGoesDown(
            @ForAll("metrics") SlaMetric metric,
            @ForAll("stories") Story story,
            @ForAll("calendars") BusinessCalendar calendar,
            @ForAll @IntRange(max = TWO_DAYS) int wait,
            @ForAll @IntRange(max = TWO_DAYS) int more) {
        Instant earlier = story.end().plus(Duration.ofMinutes(wait));
        Instant later = earlier.plus(Duration.ofMinutes(more));

        assertThat(elapsed(metric, story, calendar, earlier))
                .isLessThanOrEqualTo(elapsed(metric, story, calendar, later));
    }

    @Property(seed = "20261206")
    @Requirement(id = "I4")
    void elapsedTimeIsAtMostTheWorkingTimeSinceSubmission(
            @ForAll("metrics") SlaMetric metric,
            @ForAll("stories") Story story,
            @ForAll("calendars") BusinessCalendar calendar,
            @ForAll @IntRange(max = TWO_DAYS) int wait) {
        Instant now = story.end().plus(Duration.ofMinutes(wait));

        assertThat(elapsed(metric, story, calendar, now))
                .isLessThanOrEqualTo(calendar.workingTimeBetween(CREATED, now));
    }

    @Property(seed = "20261206")
    @Requirement(id = "I4")
    void aRunningClockCountsEveryMinuteAndAnyOtherClockStandsStill(
            @ForAll("metrics") SlaMetric metric,
            @ForAll("stories") Story story,
            @ForAll @IntRange(max = TWO_DAYS) int wait,
            @ForAll @IntRange(max = TWO_DAYS) int more) {
        Instant earlier = story.end().plus(Duration.ofMinutes(wait));
        Instant later = earlier.plus(Duration.ofMinutes(more));
        Optional<SlaClock> before = metric.measure(story.request(), story.history(), AROUND_THE_CLOCK, earlier);
        Optional<SlaClock> after = metric.measure(story.request(), story.history(), AROUND_THE_CLOCK, later);

        assertThat(after.map(SlaClock::phase)).isEqualTo(before.map(SlaClock::phase));
        Duration counted = before.filter(clock -> clock.phase() == SlaClock.Phase.RUNNING)
                .map(clock -> Duration.ofMinutes(more))
                .orElse(Duration.ZERO);
        assertThat(after.map(SlaClock::elapsed))
                .isEqualTo(before.map(clock -> clock.elapsed().plus(counted)));
    }

    private static Duration elapsed(SlaMetric metric, Story story, BusinessCalendar calendar, Instant now) {
        return metric.measure(story.request(), story.history(), calendar, now)
                .map(SlaClock::elapsed)
                .orElse(Duration.ZERO);
    }

    @Provide
    Arbitrary<BusinessCalendar> calendars() {
        return Arbitraries.of(BusinessCalendar.standard(), AROUND_THE_CLOCK);
    }

    @Provide
    Arbitrary<SlaMetric> metrics() {
        Arbitrary<Set<StatusCategory>> paused = Arbitraries.subsetOf(Arrays.stream(StatusCategory.values())
                .filter(StatusCategory::isOpen)
                .toList());
        return Combinators.combine(Arbitraries.of(SlaStart.class), Arbitraries.of(SlaStop.class), paused)
                .filter((start, stop, pausedIn) -> start != SlaStart.WORK_STARTED || stop != SlaStop.WORK_STARTED)
                .as((start, stop, pausedIn) ->
                        new SlaMetric(null, "指標", start, stop, pausedIn, Map.of(Priority.MEDIUM, Duration.ofHours(8))));
    }

    @Provide
    Arbitrary<Story> stories() {
        Arbitrary<Integer> gaps = Arbitraries.integers().between(1, 24 * 60);
        Arbitrary<Step> moves =
                Combinators.combine(gaps, Arbitraries.of(StatusCategory.class)).as(Move::new);
        Arbitrary<Step> replies = gaps.map(Reply::new);
        return Arbitraries.oneOf(moves, replies).list().ofMaxSize(8).map(SlaMetricPropertyTest::story);
    }

    private static Story story(List<Step> steps) {
        List<Activity> history = new ArrayList<>();
        StatusCategory status = StatusCategory.WAITING_FOR_SUPPORT;
        Instant at = CREATED;
        for (Step step : steps) {
            at = at.plus(Duration.ofMinutes(step.gap()));
            ActivityChange change = switch (step) {
                case Move move ->
                    new ActivityChange.StatusChanged(TestRequests.label(status), TestRequests.label(move.to()));
                case Reply reply -> new ActivityChange.Commented("返信", false);
            };
            if (step instanceof Move move) {
                status = move.to();
            }
            history.add(new Activity(new ActivityId(UUID.randomUUID()), new Actor.Person(AGENT, true), change, at));
        }
        ServiceRequest request = TestRequests.request(
                new RequestKey(new ItServiceKey("IT"), 1),
                TestRequests.status(status),
                Priority.MEDIUM,
                REPORTER,
                null,
                CREATED);
        return new Story(request, List.copyOf(history), at);
    }
}
