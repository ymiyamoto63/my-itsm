package com.example.backend.triage.application;

import com.example.backend.request.domain.RequestId;
import com.example.backend.triage.domain.Assessment;
import java.util.Optional;

public interface Assessments {

    Optional<Assessment> find(RequestId request);

    void save(RequestId request, Assessment assessment);
}
