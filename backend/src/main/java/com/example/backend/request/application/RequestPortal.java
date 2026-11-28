package com.example.backend.request.application;

import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.project.application.ProjectAdministration;
import com.example.backend.project.domain.FieldId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestType;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.RequestContent;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RequestPortal {

    private final ProjectAdministration projects;
    private final ServiceRequests requests;
    private final RequestActivities activities;

    public RequestPortal(ProjectAdministration projects, ServiceRequests requests, RequestActivities activities) {
        this.projects = projects;
        this.requests = requests;
        this.activities = activities;
    }

    @Transactional
    public ServiceRequest submit(
            User reporter,
            ProjectKey projectKey,
            RequestTypeId typeId,
            String summary,
            String details,
            Map<FieldId, String> values) {
        RequestType type = projects.getRequestType(projectKey, typeId);
        RequestContent content = RequestContent.fill(type, summary, details, values);
        return requests.open(projects.getProject(projectKey), type, content, reporter.id());
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> listMine(User reporter) {
        return requests.findByReporter(reporter.id());
    }

    @Transactional(readOnly = true)
    public ServiceRequest get(User viewer, RequestKey key) {
        return requests.findByKey(key)
                .filter(request ->
                        !isCustomer(viewer) || request.reporter().id().equals(viewer.id()))
                .orElseThrow(() -> new NotFoundException("no request " + key.value()));
    }

    @Transactional(readOnly = true)
    public List<Activity> activity(User viewer, RequestKey key) {
        return activities.findByRequest(get(viewer, key).id()).stream()
                .filter(activity -> !isCustomer(viewer) || activity.change().visibleToCustomer())
                .toList();
    }

    private static boolean isCustomer(User user) {
        return user.role() == Role.CUSTOMER;
    }
}
