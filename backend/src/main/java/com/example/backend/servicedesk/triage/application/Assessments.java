package com.example.backend.servicedesk.triage.application;

import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.triage.domain.Assessment;
import java.util.Optional;

public interface Assessments {

    Optional<Assessment> find(RequestId request);

    void save(RequestId request, Assessment assessment);
}
