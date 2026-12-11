package com.example.backend.itsm.change.application;

import com.example.backend.itsm.change.domain.ChangeFreeze;
import com.example.backend.itsm.change.domain.ChangeFreezeChanged;
import com.example.backend.itsm.change.domain.ChangeFreezeId;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ChangeFreezeCalendar {

    public static final Duration LONGEST_RANGE = Duration.ofDays(366);

    private final ChangeFreezes freezes;
    private final ApplicationEventPublisher events;

    public ChangeFreezeCalendar(ChangeFreezes freezes, ApplicationEventPublisher events) {
        this.freezes = freezes;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<ChangeFreeze> between(Instant from, Instant to) {
        if (!to.isAfter(from) || Duration.between(from, to).compareTo(LONGEST_RANGE) > 0) {
            throw new InvalidInputException("change freezes are listed for up to 366 days");
        }
        return freezes.findBetween(from, to);
    }

    @AdminOnly
    @Transactional
    public ChangeFreeze add(String name, Instant start, Instant end, User actor) {
        ChangeFreeze freeze = new ChangeFreeze(new ChangeFreezeId(UUID.randomUUID()), name, start, end);
        freezes.add(freeze);
        events.publishEvent(new ChangeFreezeChanged(actor, freeze, true));
        return freeze;
    }

    @AdminOnly
    @Transactional
    public void remove(ChangeFreezeId id, User actor) {
        ChangeFreeze freeze =
                freezes.find(id).orElseThrow(() -> new NotFoundException("no change freeze " + id.value()));
        freezes.remove(id);
        events.publishEvent(new ChangeFreezeChanged(actor, freeze, false));
    }
}
