package com.example.backend.servicedesk.task.application;

import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.RequestSubmitted;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.task.domain.TaskTemplate;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class TemplatedTasks {

    private final TaskTemplates templates;
    private final RequestTasks tasks;

    TemplatedTasks(TaskTemplates templates, RequestTasks tasks) {
        this.templates = templates;
        this.tasks = tasks;
    }

    @EventListener
    void create(RequestSubmitted event) {
        ServiceRequest request = event.request();
        RequestTypeId type = request.requestTypeId();
        if (type != null) {
            for (TaskTemplate template : templates.findFor(type)) {
                var _ = tasks.insert(request.id(), null, template.draft());
            }
        }
    }
}
