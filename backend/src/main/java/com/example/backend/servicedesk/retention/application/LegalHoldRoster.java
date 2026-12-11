package com.example.backend.servicedesk.retention.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.retention.domain.HeldTarget;
import com.example.backend.servicedesk.retention.domain.LegalHold;
import com.example.backend.servicedesk.retention.domain.LegalHoldChanged;
import com.example.backend.servicedesk.retention.domain.LegalHoldId;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class LegalHoldRoster {

    private final LegalHolds holds;
    private final ApplicationEventPublisher events;

    LegalHoldRoster(LegalHolds holds, ApplicationEventPublisher events) {
        this.holds = holds;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<LegalHold> list() {
        return holds.list();
    }

    @Transactional
    public void holdCompany(CustomerCompanyId company, User actor) {
        place(holds.company(company).orElseThrow(() -> new NotFoundException("customer company not found")), actor);
    }

    @Transactional
    public void holdRequest(RequestKey key, User actor) {
        place(holds.request(key).orElseThrow(() -> new NotFoundException("request not found")), actor);
    }

    @Transactional
    public void lift(LegalHoldId id, User actor) {
        LegalHold lifted = holds.lift(id).orElseThrow(() -> new NotFoundException("legal hold not found"));
        events.publishEvent(new LegalHoldChanged(actor, false, lifted.target().label()));
    }

    private void place(HeldTarget target, User actor) {
        if (holds.place(target, actor.id())) {
            events.publishEvent(new LegalHoldChanged(actor, true, target.label()));
        }
    }
}
