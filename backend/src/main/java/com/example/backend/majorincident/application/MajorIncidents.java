package com.example.backend.majorincident.application;

import com.example.backend.identity.domain.UserId;
import com.example.backend.majorincident.domain.MajorIncident;
import com.example.backend.majorincident.domain.ReviewDraft;
import com.example.backend.request.domain.RequestId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MajorIncidents {

    Optional<MajorIncident> find(RequestId request);

    List<MajorIncident> findLatest(int limit);

    void declare(RequestId request, UserId by, Instant at);

    void withdraw(RequestId request);

    void review(RequestId request, ReviewDraft draft, UserId by, Instant at);
}
