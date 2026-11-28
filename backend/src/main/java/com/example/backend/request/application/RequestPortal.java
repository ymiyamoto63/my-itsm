package com.example.backend.request.application;

import com.example.backend.identity.domain.User;
import com.example.backend.project.application.ProjectAdministration;
import com.example.backend.project.domain.FieldId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestType;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.ReporterAction;
import com.example.backend.request.domain.RequestContent;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.RequestStatus;
import com.example.backend.request.domain.RequestSubmitted;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class RequestPortal {

    private final ProjectAdministration projects;
    private final ServiceRequests requests;
    private final RequestActivities activities;
    private final RequestHistory history;
    private final StatusChanges statusChanges;
    private final ApplicationEventPublisher events;

    public RequestPortal(
            ProjectAdministration projects,
            ServiceRequests requests,
            RequestActivities activities,
            RequestHistory history,
            StatusChanges statusChanges,
            ApplicationEventPublisher events) {
        this.projects = projects;
        this.requests = requests;
        this.activities = activities;
        this.history = history;
        this.statusChanges = statusChanges;
        this.events = events;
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
        ServiceRequest submitted = requests.open(projects.getProject(projectKey), type, content, reporter.id());
        events.publishEvent(new RequestSubmitted(submitted));
        return submitted;
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> listMine(User reporter) {
        return requests.findByReporter(reporter.id());
    }

    @Transactional(readOnly = true)
    public ServiceRequest get(User viewer, RequestKey key) {
        return requests.findByKey(key)
                .filter(request -> request.isVisibleTo(viewer))
                .orElseThrow(() -> new NotFoundException("no request " + key.value()));
    }

    @Transactional(readOnly = true)
    public List<Activity> activity(User viewer, RequestKey key) {
        return activities.findByRequest(get(viewer, key).id()).stream()
                .filter(activity -> activity.isVisibleTo(viewer))
                .toList();
    }

    @Transactional
    public Activity reply(User reporter, RequestKey key, String body) {
        ServiceRequest request = ownRequest(reporter, key, ReporterAction.REPLY);
        Participant actor = Participant.of(reporter);
        Activity reply = history.record(request, actor, new ActivityChange.Commented(body, false));
        RequestStatus next = request.status().afterReporterReply();
        if (next == request.status()) {
            requests.touch(request.id());
        } else {
            statusChanges.move(request, actor, next);
        }
        return reply;
    }

    @Transactional
    public ServiceRequest resolve(User reporter, RequestKey key) {
        statusChanges.move(
                ownRequest(reporter, key, ReporterAction.RESOLVE), Participant.of(reporter), RequestStatus.RESOLVED);
        return get(reporter, key);
    }

    @Transactional
    public ServiceRequest reopen(User reporter, RequestKey key) {
        statusChanges.move(
                ownRequest(reporter, key, ReporterAction.REOPEN),
                Participant.of(reporter),
                RequestStatus.WAITING_FOR_SUPPORT);
        return get(reporter, key);
    }

    private ServiceRequest ownRequest(User reporter, RequestKey key, ReporterAction action) {
        ServiceRequest request = get(reporter, key);
        if (!request.isReportedBy(reporter)) {
            throw new ForbiddenException("only the reporter can do this on " + key.value());
        }
        if (!request.status().reporterActions().contains(action)) {
            throw new InvalidInputException("a " + request.status() + " request does not allow " + action);
        }
        return request;
    }
}
