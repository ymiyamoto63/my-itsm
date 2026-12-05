package com.example.backend.itsm.majorincident.application;

import com.example.backend.itsm.majorincident.domain.MajorIncident;
import com.example.backend.itsm.majorincident.domain.ReviewDraft;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface MajorIncidents {

    Optional<MajorIncident> find(RequestId request);

    List<MajorIncident> findLatest(Set<ItServiceKey> hidden, int limit);

    void declare(RequestId request, UserId by, Instant at);

    void withdraw(RequestId request);

    void review(RequestId request, ReviewDraft draft, UserId by, Instant at);
}
