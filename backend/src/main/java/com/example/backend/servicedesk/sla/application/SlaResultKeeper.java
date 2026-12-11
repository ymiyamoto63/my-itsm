package com.example.backend.servicedesk.sla.application;

import com.example.backend.servicedesk.request.domain.ActivityRecorded;
import com.example.backend.servicedesk.requestmove.domain.RequestMoved;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class SlaResultKeeper {

    private final SlaMeter meter;
    private final SlaResults results;

    SlaResultKeeper(SlaMeter meter, SlaResults results) {
        this.meter = meter;
        this.results = results;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void recorded(ActivityRecorded event) {
        meter.keepResultsOf(event.request().id(), event.activity().change());
    }

    @EventListener
    void moved(RequestMoved event) {
        results.forgetAll(event.after().id());
    }
}
