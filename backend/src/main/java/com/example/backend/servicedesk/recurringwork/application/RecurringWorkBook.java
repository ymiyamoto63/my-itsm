package com.example.backend.servicedesk.recurringwork.application;

import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.BusinessCalendars;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.servicedesk.recurringwork.domain.RecurringWork;
import com.example.backend.servicedesk.recurringwork.domain.RecurringWorkChanged;
import com.example.backend.servicedesk.recurringwork.domain.RecurringWorkDraft;
import com.example.backend.servicedesk.recurringwork.domain.RecurringWorkId;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class RecurringWorkBook {

    public static final int MAX_PER_SERVICE = 50;

    private final RecurringWorks works;
    private final ItServiceAdministration itServices;
    private final ItServiceStewards stewards;
    private final ItServiceReach reach;
    private final BusinessCalendars calendars;
    private final Users users;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    RecurringWorkBook(
            RecurringWorks works,
            ItServiceAdministration itServices,
            ItServiceStewards stewards,
            ItServiceReach reach,
            BusinessCalendars calendars,
            Users users,
            ApplicationEventPublisher events,
            Clock clock) {
        this.works = works;
        this.itServices = itServices;
        this.stewards = stewards;
        this.reach = reach;
        this.calendars = calendars;
        this.users = users;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<RecurringWorks.Scheduled> list(ItServiceKey key) {
        return works.list(itServices.getItService(key).id());
    }

    @Transactional
    public RecurringWorks.Scheduled add(User actor, ItServiceKey key, RecurringWorkDraft draft) {
        stewards.check(actor, key);
        ItService itService = itServices.getItService(key);
        if (works.count(itService.id()) >= MAX_PER_SERVICE) {
            throw new ConflictException("a service has at most " + MAX_PER_SERVICE + " recurring works");
        }
        RecurringWork work = draft.as(new RecurringWorkId(UUID.randomUUID()));
        save(actor, itService, null, work);
        return scheduled(itService, work);
    }

    @Transactional
    public RecurringWorks.Scheduled change(User actor, ItServiceKey key, RecurringWorkId id, RecurringWorkDraft draft) {
        stewards.check(actor, key);
        ItService itService = itServices.getItService(key);
        RecurringWork before = existing(itService, id);
        RecurringWork after = draft.as(id);
        save(actor, itService, before, after);
        return scheduled(itService, after);
    }

    @Transactional
    public void remove(User actor, ItServiceKey key, RecurringWorkId id) {
        stewards.check(actor, key);
        ItService itService = itServices.getItService(key);
        RecurringWork work = existing(itService, id);
        works.remove(id);
        events.publishEvent(new RecurringWorkChanged(actor, key, describe(work), null, work.summary()));
    }

    private void save(User actor, ItService itService, @Nullable RecurringWork before, RecurringWork after) {
        var _ = itServices.getRequestType(itService.key(), after.requestType());
        User reporter = users.findAccountById(after.reporter())
                .filter(account -> !account.deactivated())
                .map(UserAccount::user)
                .filter(user -> reach.admits(user, itService.key()))
                .orElseThrow(() -> new InvalidInputException(
                        "the reporter must be able to use " + itService.key().value()));
        works.save(itService.id(), after, nextRun(itService, after));
        String described = describe(after) + " / " + reporter.displayName();
        String previous = before == null ? null : describe(before) + " / " + reporterName(before);
        if (!described.equals(previous)) {
            events.publishEvent(new RecurringWorkChanged(actor, itService.key(), previous, described, after.summary()));
        }
    }

    private String reporterName(RecurringWork work) {
        return users.findById(work.reporter()).map(User::displayName).orElse("");
    }

    private @Nullable Instant nextRun(ItService itService, RecurringWork work) {
        if (!work.enabled()) {
            return null;
        }
        BusinessCalendar calendar = calendars.find(itService.id());
        return work.recurrence()
                .nextAfter(LocalDateTime.now(clock.withZone(calendar.zone())), calendar::isWorkingDay)
                .map(occurrence -> occurrence.at().atZone(calendar.zone()).toInstant())
                .orElse(null);
    }

    private RecurringWorks.Scheduled scheduled(ItService itService, RecurringWork work) {
        return works.list(itService.id()).stream()
                .filter(scheduled -> scheduled.work().id().equals(work.id()))
                .findFirst()
                .orElseThrow();
    }

    private RecurringWork existing(ItService itService, RecurringWorkId id) {
        return works.find(itService.id(), id)
                .orElseThrow(() -> new NotFoundException("no recurring work " + id.value()));
    }

    private static String describe(RecurringWork work) {
        return work.summary() + " / " + work.recurrence().describe() + (work.enabled() ? "" : " / 停止中");
    }
}
