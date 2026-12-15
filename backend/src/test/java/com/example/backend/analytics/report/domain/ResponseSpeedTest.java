package com.example.backend.analytics.report.domain;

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
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.TestRequests;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ResponseSpeedTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    private static final Participant REPORTER = new Participant(new UserId(UUID.randomUUID()), "アリス");
    private static final Participant AGENT = new Participant(new UserId(UUID.randomUUID()), "担当者");
    private static final Participant PARTICIPANT = new Participant(new UserId(UUID.randomUUID()), "参加者のお客様");

    private final Map<RequestId, List<Activity>> histories = new HashMap<>();

    @Test
    @Requirement(id = "R69-0-290", value = "対応の速さは、スタッフの最初の返信までと最後の解決までを営業時間で測った平均で、返信や解決が無ければ出さない")
    void theMeanTimesCountWorkingHoursToTheFirstReplyOfStaffAndToTheLastResolution() {
        ServiceRequest quick = request(1, StatusCategory.RESOLVED, at(1, 10, 0));
        history(
                quick,
                comment(REPORTER, false, at(1, 10, 5)),
                comment(PARTICIPANT, false, at(1, 10, 8)),
                comment(AGENT, true, at(1, 10, 10)),
                comment(AGENT, false, at(1, 10, 30)),
                comment(AGENT, false, at(1, 11, 0)),
                move(StatusCategory.WAITING_FOR_SUPPORT, StatusCategory.RESOLVED, at(1, 11, 0)),
                move(StatusCategory.RESOLVED, StatusCategory.IN_PROGRESS, at(1, 12, 0)),
                move(StatusCategory.IN_PROGRESS, StatusCategory.CLOSED, at(1, 13, 0)),
                move(StatusCategory.CLOSED, StatusCategory.RESOLVED, at(1, 14, 0)));
        ServiceRequest overnight = request(2, StatusCategory.CLOSED, at(1, 17, 0));
        history(
                overnight,
                comment(AGENT, false, at(2, 9, 30)),
                move(StatusCategory.WAITING_FOR_SUPPORT, StatusCategory.CLOSED, at(2, 10, 0)));
        ServiceRequest reopened = request(3, StatusCategory.IN_PROGRESS, at(1, 10, 0));
        history(
                reopened,
                move(StatusCategory.WAITING_FOR_SUPPORT, StatusCategory.RESOLVED, at(1, 10, 20)),
                move(StatusCategory.RESOLVED, StatusCategory.IN_PROGRESS, at(1, 10, 40)));
        ServiceRequest untouched = request(4, StatusCategory.WAITING_FOR_SUPPORT, at(1, 10, 0));

        ResponseSpeed speed = ResponseSpeed.of(
                List.of(quick, overnight, reopened, untouched), histories, BusinessCalendar.standard());

        assertThat(speed).isEqualTo(new ResponseSpeed(2, 60L, 2, 150L));
    }

    @Test
    @Requirement(id = "R69-0-290")
    void withoutRepliesOrResolutionsThereIsNoMean() {
        ResponseSpeed speed = ResponseSpeed.of(
                List.of(request(1, StatusCategory.WAITING_FOR_SUPPORT, at(1, 10, 0))),
                histories,
                BusinessCalendar.standard());

        assertThat(speed).isEqualTo(new ResponseSpeed(0, null, 0, null));
    }

    private void history(ServiceRequest request, Activity... activities) {
        histories.put(request.id(), List.of(activities));
    }

    private static Activity comment(Participant actor, boolean internal, Instant when) {
        return new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Person(actor, actor.equals(AGENT)),
                new ActivityChange.Commented("返信", internal),
                when);
    }

    private static Activity move(StatusCategory from, StatusCategory to, Instant when) {
        return new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Person(AGENT, true),
                new ActivityChange.StatusChanged(TestRequests.label(from), TestRequests.label(to)),
                when);
    }

    private static ServiceRequest request(int number, StatusCategory status, Instant created) {
        return TestRequests.request(
                new RequestKey(new ItServiceKey("IT"), number),
                TestRequests.status(status),
                Priority.MEDIUM,
                REPORTER,
                null,
                created);
    }

    private static Instant at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute).atZone(TOKYO).toInstant();
    }
}
