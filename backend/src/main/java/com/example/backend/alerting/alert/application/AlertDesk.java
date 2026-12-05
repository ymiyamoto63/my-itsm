package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.Alert;
import com.example.backend.alerting.alert.domain.AlertId;
import com.example.backend.alerting.alert.domain.AlertStatus;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.application.AgentScope;
import com.example.backend.platform.supportdesk.application.SupportDesks;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDesk;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.application.RequestRaising;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class AlertDesk {

    public static final int LIST_LIMIT = 200;

    private final SupportDesks supportDesks;
    private final Alerts alerts;
    private final Users users;
    private final RequestRaising raising;
    private final AgentScope scope;

    public AlertDesk(SupportDesks supportDesks, Alerts alerts, Users users, RequestRaising raising, AgentScope scope) {
        this.supportDesks = supportDesks;
        this.alerts = alerts;
        this.users = users;
        this.raising = raising;
        this.scope = scope;
    }

    @Transactional(readOnly = true)
    public AlertListing list(SupportDeskKey key, AlertStatus status) {
        SupportDesk supportDesk =
                supportDesks.findByKey(key).orElseThrow(() -> new NotFoundException("no supportDesk " + key.value()));
        return listingOf(alerts.findBySupportDesk(supportDesk.id(), status, LIST_LIMIT));
    }

    @Transactional(readOnly = true)
    public AlertListing get(AlertId id, User viewer) {
        return listingOf(List.of(find(id, viewer)));
    }

    @Transactional
    public AlertListing acknowledge(AlertId id, User actor) {
        if (!alerts.acknowledge(find(id, actor).id(), actor.id())) {
            throw new ConflictException("only an open alert can be acknowledged");
        }
        return get(id, actor);
    }

    @Transactional
    public AlertListing close(AlertId id, User actor) {
        if (!alerts.close(find(id, actor).id(), actor.id())) {
            throw new ConflictException("the alert is already closed");
        }
        return get(id, actor);
    }

    @Transactional
    public AlertListing openRequest(AlertId id, RequestTypeId type, User actor) {
        Alert alert = find(id, actor);
        ServiceRequest opened =
                raising.raise(actor, alert.supportDesk(), type, alert.message(), alert.description(), alert.priority());
        if (!alerts.linkRequest(id, opened.id())) {
            throw new ConflictException("a request was already made from this alert");
        }
        return get(id, actor);
    }

    private Alert find(AlertId id, User viewer) {
        return alerts.find(id)
                .filter(alert -> scope.handles(viewer, alert.supportDesk()))
                .orElseThrow(() -> new NotFoundException("no alert " + id.value()));
    }

    private AlertListing listingOf(List<Alert> found) {
        Map<UserId, User> people = new LinkedHashMap<>();
        found.stream()
                .flatMap(alert -> Stream.of(alert.responder(), alert.acknowledgedBy(), alert.closedBy()))
                .filter(Objects::nonNull)
                .distinct()
                .forEach(id -> users.findById(id).ifPresent(user -> people.put(id, user)));
        return new AlertListing(found, people);
    }
}
