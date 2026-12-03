package com.example.backend.task.application;

import com.example.backend.request.application.RequestChanges;
import com.example.backend.request.domain.RequestId;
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
