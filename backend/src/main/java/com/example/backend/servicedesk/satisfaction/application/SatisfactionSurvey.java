package com.example.backend.servicedesk.satisfaction.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.request.application.RequestPortal;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.satisfaction.domain.Satisfaction;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.ForbiddenException;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class SatisfactionSurvey {

    private final RequestPortal portal;
    private final Satisfactions satisfactions;
    private final Clock clock;

    public SatisfactionSurvey(RequestPortal portal, Satisfactions satisfactions, Clock clock) {
        this.clock = clock;
        this.portal = portal;
        this.satisfactions = satisfactions;
    }

    @Transactional(readOnly = true)
    public Optional<Satisfaction> of(User viewer, RequestKey key) {
        ServiceRequest request = portal.get(viewer, key);
        if (!viewer.role().isStaff() && !request.isReportedBy(viewer)) {
            return Optional.empty();
        }
        return satisfactions.find(request.id());
    }

    @Transactional
    public Satisfaction rate(User reporter, RequestKey key, int rating, String comment) {
        ServiceRequest request = portal.get(reporter, key);
        if (!request.isReportedBy(reporter)) {
            throw new ForbiddenException("only the reporter rates " + key.value());
        }
        if (request.status().category().isOpen()) {
            throw new ConflictException(key.value() + " is not resolved yet");
        }
        Satisfaction satisfaction = new Satisfaction(rating, comment, clock.instant());
        satisfactions.save(request.id(), satisfaction);
        return satisfaction;
    }
}
