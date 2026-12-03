package com.example.backend.task.application;

import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.request.domain.RequestSubmitted;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.task.domain.TaskTemplate;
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
