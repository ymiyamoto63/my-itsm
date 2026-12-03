package com.example.backend.triage.application;

import com.example.backend.identity.domain.User;
import com.example.backend.request.application.RequestChanges;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.triage.domain.Assessment;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class Triage {

    private final RequestChanges requests;
    private final Assessments assessments;

    public Triage(RequestChanges requests, Assessments assessments) {
        this.requests = requests;
        this.assessments = assessments;
    }

    @Transactional(readOnly = true)
    public Optional<Assessment> of(RequestKey key) {
        return assessments.find(requests.get(key).id());
    }

    @Transactional
    public Assessment assess(User agent, RequestKey key, Assessment assessment) {
        assessments.save(requests.get(key).id(), assessment);
        requests.changePriority(key, Actor.of(agent), assessment.priority());
        return assessment;
    }
}
