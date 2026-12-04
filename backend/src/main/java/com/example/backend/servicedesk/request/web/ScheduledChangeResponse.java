package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ScheduledChange;
import java.util.List;

record ScheduledChangeResponse(RequestResponse request, List<String> overlaps) {

    static ScheduledChangeResponse of(ScheduledChange change, User viewer) {
        return new ScheduledChangeResponse(
                RequestResponse.of(change.request(), viewer),
                change.overlaps().stream().map(RequestKey::value).toList());
    }
}
