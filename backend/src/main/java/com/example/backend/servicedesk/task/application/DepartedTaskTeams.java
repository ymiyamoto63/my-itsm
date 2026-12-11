package com.example.backend.servicedesk.task.application;

import com.example.backend.platform.itservice.domain.ItServiceSetting;
import com.example.backend.platform.itservice.domain.ItServiceSettingChanged;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class DepartedTaskTeams {

    private final RequestTasks tasks;
    private final TaskTemplates templates;

    DepartedTaskTeams(RequestTasks tasks, TaskTemplates templates) {
        this.tasks = tasks;
        this.templates = templates;
    }

    @EventListener
    void itServiceChanged(ItServiceSettingChanged change) {
        if (change.setting() == ItServiceSetting.DETAILS) {
            tasks.releaseUnfinishedTeamsOfAnotherDepartment(change.itService());
            templates.releaseTeamsOfAnotherDepartment(change.itService());
        }
    }
}
