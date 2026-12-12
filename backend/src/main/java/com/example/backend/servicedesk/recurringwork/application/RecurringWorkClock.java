package com.example.backend.servicedesk.recurringwork.application;

import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.BusinessCalendars;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.application.RequestTypes;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.servicedesk.recurringwork.domain.Occurrence;
import com.example.backend.servicedesk.recurringwork.domain.RecurringWork;
import com.example.backend.servicedesk.request.application.RequestOpening;
import com.example.backend.servicedesk.request.domain.RequestContent;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class RecurringWorkClock {

    private final RecurringWorks works;
    private final ItServices itServices;
    private final RequestTypes requestTypes;
    private final BusinessCalendars calendars;
    private final Users users;
    private final RequestOpening opening;
    private final TransactionTemplate transactions;
    private final Clock clock;

    RecurringWorkClock(
            RecurringWorks works,
            ItServices itServices,
            RequestTypes requestTypes,
            BusinessCalendars calendars,
            Users users,
            RequestOpening opening,
            TransactionTemplate transactions,
            Clock clock) {
        this.works = works;
        this.itServices = itServices;
        this.requestTypes = requestTypes;
        this.calendars = calendars;
        this.users = users;
        this.opening = opening;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.recurring-work.schedule}", zone = "Asia/Tokyo")
    public void tick() {
        Instant now = clock.instant();
        for (RecurringWorks.Due due : transactions.execute(status -> works.due(now))) {
            transactions.executeWithoutResult(status -> raise(due, now));
        }
    }

    private void raise(RecurringWorks.Due due, Instant now) {
        RecurringWork work = due.work();
        BusinessCalendar calendar = calendars.find(due.itServiceId());
        ZoneId zone = calendar.zone();
        LocalDateTime scheduled = LocalDateTime.ofInstant(due.nextRunAt(), zone);
        Optional<Occurrence> occurrence =
                work.recurrence().nextAfter(scheduled.minusMinutes(1), calendar::isWorkingDay);
        Instant next = work.recurrence()
                .nextAfter(LocalDateTime.ofInstant(now, zone), calendar::isWorkingDay)
                .map(found -> found.at().atZone(zone).toInstant())
                .orElse(null);
        if (!works.advance(work.id(), due.nextRunAt(), next) || occurrence.isEmpty()) {
            return;
        }
        ItService itService = itServices.findByKey(due.itService()).orElseThrow();
        RequestType type =
                requestTypes.find(due.itServiceId(), work.requestType()).orElseThrow();
        User reporter = users.findById(work.reporter()).orElseThrow();
        var _ = opening.open(
                reporter,
                itService,
                type,
                new RequestContent(work.summaryFor(occurrence.get().scheduledFor()), work.details(), List.of()),
                work.priority());
    }
}
