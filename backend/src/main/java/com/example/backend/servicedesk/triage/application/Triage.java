package com.example.backend.servicedesk.triage.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.triage.domain.Assessment;
import com.example.backend.shared.application.StaffOnly;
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
        assessments.save(requests.editable(key).id(), assessment);
        requests.changePriority(key, Actor.of(agent), assessment.priority());
        return assessment;
    }
}
