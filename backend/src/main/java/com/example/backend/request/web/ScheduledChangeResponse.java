package com.example.backend.request.web;

import com.example.backend.identity.domain.User;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ScheduledChange;
import java.util.List;

record ScheduledChangeResponse(RequestResponse request, List<String> overlaps) {

    static ScheduledChangeResponse of(ScheduledChange change, User viewer) {
        return new ScheduledChangeResponse(
                RequestResponse.of(change.request(), viewer),
                change.overlaps().stream().map(RequestKey::value).toList());
    }
}
