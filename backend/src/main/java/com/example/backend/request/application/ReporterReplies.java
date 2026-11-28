package com.example.backend.request.application;

import com.example.backend.identity.domain.User;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.RequestStatus;
import com.example.backend.request.domain.ServiceRequest;
import org.springframework.stereotype.Component;

@Component
class ReporterReplies {

    private final ServiceRequests requests;
    private final RequestHistory history;
    private final StatusChanges statusChanges;

    ReporterReplies(ServiceRequests requests, RequestHistory history, StatusChanges statusChanges) {
        this.requests = requests;
        this.history = history;
        this.statusChanges = statusChanges;
    }

    Activity reply(ServiceRequest request, User reporter, String body) {
        Participant actor = Participant.of(reporter);
        Activity reply = history.record(request, actor, new ActivityChange.Commented(body, false));
        RequestStatus next = request.status().afterReporterReply();
        if (next == request.status()) {
            requests.touch(request.id());
        } else {
            statusChanges.move(request, actor, next);
        }
        return reply;
    }
}
