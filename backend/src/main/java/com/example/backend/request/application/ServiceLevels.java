package com.example.backend.request.application;

import com.example.backend.project.application.ProjectAdministration;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.SlaClock;
import com.example.backend.request.domain.SlaGoals;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServiceLevels {

    public static final int MAX_REQUESTS = 200;

    private final ProjectAdministration projects;
    private final ProjectSlaGoals goals;
    private final ServiceRequests requests;
    private final SlaMeter meter;

    public ServiceLevels(
            ProjectAdministration projects, ProjectSlaGoals goals, ServiceRequests requests, SlaMeter meter) {
        this.projects = projects;
        this.goals = goals;
        this.requests = requests;
        this.meter = meter;
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public Map<RequestKey, List<SlaClock>> measure(List<RequestKey> keys) {
        if (keys.size() > MAX_REQUESTS) {
            throw new InvalidInputException("SLAs can be measured for at most " + MAX_REQUESTS + " requests at once");
        }
        return meter.measure(requests.findByKeys(keys));
    }

    @AdminOnly
    @Transactional(readOnly = true)
    public SlaGoals goals(ProjectKey key) {
        return goals.find(projects.getProject(key).id());
    }

    @AdminOnly
    @Transactional
    public SlaGoals updateGoals(ProjectKey key, SlaGoals updated) {
        goals.save(projects.getProject(key).id(), updated);
        return updated;
    }
}
