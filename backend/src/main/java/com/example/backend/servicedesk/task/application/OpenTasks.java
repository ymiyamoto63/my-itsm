package com.example.backend.servicedesk.task.application;

import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.RequestId;
import org.springframework.stereotype.Component;

@Component
class OpenTasks implements RequestChanges.UnfinishedWork {

    private final RequestTasks tasks;

    OpenTasks(RequestTasks tasks) {
        this.tasks = tasks;
    }

    @Override
    public boolean remainsFor(RequestId request) {
        return tasks.hasOpen(request);
    }
}
